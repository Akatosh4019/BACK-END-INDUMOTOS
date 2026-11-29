package pe.indumotos.application;
import java.util.*;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import pe.indumotos.application.seguridad.PermisoService;
@Service
public class EnsamblajeService {
 public record Entrada(long motocicletaId,String mecanico,String observacion,Long reposicionId){}
 public record Pedido(long id,long motocicletaId,String marca,String modelo,String color,String chasis,String mecanico,String estado,String observacion,String solicitante,OffsetDateTime fecha,Long reposicionId){}
 public record Envio(long id,OffsetDateTime enviadaEn,String coordinador){}
 private final JdbcTemplate db;private final ComercialService comercial;private final PermisoService permisos;
 public EnsamblajeService(JdbcTemplate db,ComercialService comercial,PermisoService permisos){this.db=db;this.comercial=comercial;this.permisos=permisos;}
 private String rol(String actor){return db.queryForObject("SELECT r.codigo FROM usuario u JOIN rol r ON r.id_rol=u.id_rol WHERE u.nombre_usuario=? AND u.estado='ACTIVO'",String.class,actor);}
 private void coordinador(String actor){if(!Set.of("ADMIN","FACTURACION").contains(rol(actor))||!permisos.permitido(actor,"VENTA_ATENDER"))throw error(HttpStatus.FORBIDDEN,"Solo Facturación o Administración coordina estos pedidos.");}
 private void lector(String actor){if(!Set.of("ADMIN","FACTURACION","ALMACEN").contains(rol(actor)))throw error(HttpStatus.FORBIDDEN,"No tienes acceso a esta bandeja.");}
 public List<String> mecanicos(String actor){coordinador(actor);return db.query("SELECT nombre FROM mecanico_taller WHERE activo ORDER BY nombre",(r,n)->r.getString(1));}
 public List<Pedido> listar(String actor){lector(actor);return db.query("SELECT p.*,m.marca,m.modelo,m.color,m.chasis_completo,u.nombre_usuario FROM pedido_armado p JOIN motocicleta m ON m.id_motocicleta=p.id_motocicleta JOIN usuario u ON u.id_usuario=p.id_solicitante ORDER BY p.id_pedido DESC LIMIT 100",(r,n)->new Pedido(r.getLong("id_pedido"),r.getLong("id_motocicleta"),r.getString("marca"),r.getString("modelo"),r.getString("color"),r.getString("chasis_completo"),r.getString("mecanico_nombre"),r.getString("estado"),r.getString("observacion"),r.getString("nombre_usuario"),r.getObject("creada_en",OffsetDateTime.class),r.getObject("id_reposicion",Long.class)));}
 @Transactional public Pedido crear(Entrada e,String actor){coordinador(actor);if(e==null)throw error(HttpStatus.BAD_REQUEST,"Completa el pedido.");
 if(db.query("SELECT id_motocicleta FROM motocicleta WHERE id_motocicleta=? FOR UPDATE",(r,n)->r.getLong(1),e.motocicletaId()).isEmpty())throw error(HttpStatus.NOT_FOUND,"Moto no encontrada.");
 var m=comercial.moto(e.motocicletaId(),actor);
 if(!m.preparacion().equals("EN_CAJA"))throw error(HttpStatus.CONFLICT,"Solo se puede pedir ensamblaje de una moto en caja.");
 if(!Set.of("DISPONIBLE","VENDIDA").contains(m.disponibilidad()))throw error(HttpStatus.CONFLICT,"Revisa la disponibilidad, el tránsito o los bloqueos de la moto.");
 if(m.armadoPendiente())throw error(HttpStatus.CONFLICT,"La moto ya tiene un pedido de ensamblaje activo.");
 String mecanico=e.mecanico()==null?"":e.mecanico().trim().toUpperCase(Locale.ROOT);
 if(!mecanicos(actor).contains(mecanico))throw error(HttpStatus.BAD_REQUEST,"Selecciona un mecánico de la lista.");
 String nota=e.observacion()==null?"":e.observacion().trim();if(nota.length()>1000)throw error(HttpStatus.BAD_REQUEST,"La observación admite hasta 1000 caracteres.");
 if(e.reposicionId()!=null){
  if(!Boolean.TRUE.equals(db.queryForObject("SELECT EXISTS(SELECT 1 FROM solicitud_ensamblaje s JOIN solicitud_ensamblaje_estado_actual a ON a.id_solicitud=s.id_solicitud JOIN solicitud_ensamblaje_detalle d ON d.id_solicitud=s.id_solicitud WHERE s.id_solicitud=? AND a.estado IN ('PENDIENTE','EN_PREPARACION') AND lower(d.marca)=lower(?) AND lower(d.modelo)=lower(?) AND lower(d.color)=lower(?))",Boolean.class,e.reposicionId(),m.marca(),m.modelo(),m.color())))throw error(HttpStatus.CONFLICT,"La moto no corresponde a una reposición activa.");
  enviar(e.reposicionId(),actor);
 }
 long id=db.queryForObject("INSERT INTO pedido_armado(id_motocicleta,id_solicitante,mecanico_nombre,observacion,id_reposicion) SELECT ?,id_usuario,?,?,? FROM usuario WHERE nombre_usuario=? RETURNING id_pedido",Long.class,e.motocicletaId(),mecanico,nota,e.reposicionId(),actor);
 evento(id,"PENDIENTE",actor);return listar(actor).stream().filter(p->p.id()==id).findFirst().orElseThrow();
 }
 @Transactional public void avanzar(long id,String estado,String actor){
 if(!Set.of("ADMIN","ALMACEN").contains(rol(actor))||!permisos.permitido(actor,"PREPARACION_ACTUALIZAR"))throw error(HttpStatus.FORBIDDEN,"Solo Almacén puede registrar el avance de este pedido.");
 Long moto=db.query("SELECT id_motocicleta FROM pedido_armado WHERE id_pedido=?",(r,n)->r.getLong(1),id).stream().findFirst().orElseThrow(()->error(HttpStatus.NOT_FOUND,"Pedido no encontrado."));
 db.queryForObject("SELECT id_motocicleta FROM motocicleta WHERE id_motocicleta=? FOR UPDATE",Long.class,moto);
 String actual=db.queryForObject("SELECT estado FROM pedido_armado WHERE id_pedido=? FOR UPDATE",String.class,id);
 if(!(actual.equals("PENDIENTE")&&"EN_PROCESO".equals(estado)||actual.equals("EN_PROCESO")&&"TERMINADO".equals(estado)))throw error(HttpStatus.CONFLICT,"Actualiza la bandeja: ese cambio no corresponde al estado actual.");
 db.update("UPDATE pedido_armado SET estado=?,actualizado_en=CURRENT_TIMESTAMP WHERE id_pedido=?",estado,id);
 db.update("INSERT INTO preparacion_motocicleta_evento(id_motocicleta,estado,motivo,id_actor) SELECT ?,?, ?,id_usuario FROM usuario WHERE nombre_usuario=?",moto,estado.equals("TERMINADO")?"ARMADA":"EN_ENSAMBLAJE","Avance del pedido de ensamblaje #"+id,actor);evento(id,estado,actor);
 }
 private void evento(long id,String estado,String actor){db.update("INSERT INTO pedido_armado_evento(id_pedido,estado,id_actor) SELECT ?,?,id_usuario FROM usuario WHERE nombre_usuario=?",id,estado,actor);}
 public List<Envio> envios(String actor){boolean propio="COMERCIAL".equals(rol(actor));if(!propio)lector(actor);return db.query("SELECT s.id_solicitud,s.enviada_almacen_en,u.nombre_usuario FROM solicitud_ensamblaje s LEFT JOIN usuario u ON u.id_usuario=s.id_coordinador WHERE (? OR s.id_solicitante=(SELECT id_usuario FROM usuario WHERE nombre_usuario=?)) ORDER BY s.id_solicitud DESC",(r,n)->new Envio(r.getLong(1),r.getObject(2,OffsetDateTime.class),r.getString(3)),!propio,actor);}
 @Transactional public void enviar(long id,String actor){coordinador(actor);
 String estado=db.query("SELECT e.estado FROM solicitud_ensamblaje s JOIN solicitud_ensamblaje_estado_actual e ON e.id_solicitud=s.id_solicitud WHERE s.id_solicitud=? FOR UPDATE OF s",(r,n)->r.getString(1),id).stream().findFirst().orElseThrow(()->error(HttpStatus.NOT_FOUND,"Reposición no encontrada."));
 if(!Set.of("PENDIENTE","EN_PREPARACION").contains(estado))throw error(HttpStatus.CONFLICT,"Esta reposición ya no admite envío.");
 db.update("UPDATE solicitud_ensamblaje SET enviada_almacen_en=CURRENT_TIMESTAMP,id_coordinador=(SELECT id_usuario FROM usuario WHERE nombre_usuario=?) WHERE id_solicitud=? AND enviada_almacen_en IS NULL",actor,id);
 }
 private ResponseStatusException error(HttpStatus s,String m){return new ResponseStatusException(s,m);}
}
