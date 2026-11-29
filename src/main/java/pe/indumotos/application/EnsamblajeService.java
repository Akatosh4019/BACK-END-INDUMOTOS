package pe.indumotos.application;

import pe.indumotos.application.ventas.solicitudes.SolicitudesVenta;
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
 public record Pedido(long id,long motocicletaId,String marca,String modelo,String color,String chasis,String mecanico,String estado,String observacion,String solicitante,OffsetDateTime fecha,Long reposicionId,OffsetDateTime actualizadoEn,String vistoPor,OffsetDateTime vistoEn){}
 public record Cambio(String estado,String estadoEsperado,OffsetDateTime actualizadoEn,boolean confirmarTerminada,String motivo){}
 public record Evento(String estado,String actor,String motivo,OffsetDateTime fecha){}
 public record Envio(long id,OffsetDateTime enviadaEn,String coordinador){}
 private final JdbcTemplate db;private final SolicitudesVenta comercial;private final PermisoService permisos;
 public EnsamblajeService(JdbcTemplate db,SolicitudesVenta comercial,PermisoService permisos){this.db=db;this.comercial=comercial;this.permisos=permisos;}
 private String rol(String actor){return db.queryForObject("SELECT r.codigo FROM usuario u JOIN rol r ON r.id_rol=u.id_rol WHERE u.nombre_usuario=? AND u.estado='ACTIVO'",String.class,actor);}
 private void coordinador(String actor){if(!Set.of("ADMIN","FACTURACION").contains(rol(actor))||!permisos.permitido(actor,"VENTA_ATENDER"))throw error(HttpStatus.FORBIDDEN,"Solo Facturación o Administración coordina estos pedidos.");}
 private void lector(String actor){if(!Set.of("ADMIN","FACTURACION","ALMACEN","ENSAMBLAJE").contains(rol(actor)))throw error(HttpStatus.FORBIDDEN,"No tienes acceso a esta bandeja.");}
 public List<String> mecanicos(String actor){coordinador(actor);return db.query("SELECT nombre FROM mecanico_taller WHERE activo ORDER BY nombre",(r,n)->r.getString(1));}
 public List<Pedido> listar(String actor){lector(actor);boolean equipo=Set.of("ADMIN","FACTURACION").contains(rol(actor));return db.query("SELECT p.*,m.marca,m.modelo,m.color,m.chasis_completo,u.nombre_usuario,v.nombre_usuario AS lector FROM pedido_armado p JOIN motocicleta m ON m.id_motocicleta=p.id_motocicleta JOIN usuario u ON u.id_usuario=p.id_solicitante LEFT JOIN usuario v ON v.id_usuario=p.visto_por WHERE (? OR p.id_destinatario=(SELECT id_usuario FROM usuario WHERE nombre_usuario=?)) ORDER BY p.id_pedido DESC LIMIT 100",(r,n)->new Pedido(r.getLong("id_pedido"),r.getLong("id_motocicleta"),r.getString("marca"),r.getString("modelo"),r.getString("color"),r.getString("chasis_completo"),r.getString("mecanico_nombre"),r.getString("estado"),r.getString("observacion"),r.getString("nombre_usuario"),r.getObject("creada_en",OffsetDateTime.class),r.getObject("id_reposicion",Long.class),r.getObject("actualizado_en",OffsetDateTime.class),r.getString("lector"),r.getObject("visto_en",OffsetDateTime.class)),equipo,actor);}
 private void acceso(long id,String actor,boolean modificar){lector(actor);boolean admin="ADMIN".equals(rol(actor));boolean equipo=!modificar&&"FACTURACION".equals(rol(actor));
 if(!Boolean.TRUE.equals(db.queryForObject("SELECT EXISTS(SELECT 1 FROM pedido_armado p WHERE p.id_pedido=? AND (? OR p.id_destinatario=(SELECT id_usuario FROM usuario WHERE nombre_usuario=?)))",Boolean.class,id,admin||equipo,actor)))throw error(HttpStatus.FORBIDDEN,"Este pedido pertenece a otro mecánico.");}
 @Transactional public Pedido ver(long id,String actor){acceso(id,actor,false);
 if(Set.of("ALMACEN","ENSAMBLAJE").contains(rol(actor)))db.update("UPDATE pedido_armado SET visto_por=(SELECT id_usuario FROM usuario WHERE nombre_usuario=?),visto_en=CURRENT_TIMESTAMP WHERE id_pedido=? AND visto_en IS NULL",actor,id);
 return listar(actor).stream().filter(p->p.id()==id).findFirst().orElseThrow(()->error(HttpStatus.NOT_FOUND,"Pedido no encontrado."));}
 public List<Evento> historial(long id,String actor){acceso(id,actor,false);return db.query("SELECT e.estado,u.nombre_usuario,e.motivo,e.fecha FROM pedido_armado_evento e JOIN usuario u ON u.id_usuario=e.id_actor WHERE e.id_pedido=? ORDER BY e.id_evento",(r,n)->new Evento(r.getString(1),r.getString(2),r.getString(3),r.getObject(4,OffsetDateTime.class)),id);}
 @Transactional public Pedido crear(Entrada e,String actor){coordinador(actor);if(e==null)throw error(HttpStatus.BAD_REQUEST,"Completa el pedido.");
 if(db.query("SELECT id_motocicleta FROM motocicleta WHERE id_motocicleta=? FOR UPDATE",(r,n)->r.getLong(1),e.motocicletaId()).isEmpty())throw error(HttpStatus.NOT_FOUND,"Moto no encontrada.");
 var m=comercial.moto(e.motocicletaId(),actor);
 if(!m.preparacion().equals("EN_CAJA"))throw error(HttpStatus.CONFLICT,"Solo se puede pedir ensamblaje de una moto en caja.");
 if(!Set.of("DISPONIBLE","VENDIDA").contains(m.disponibilidad()))throw error(HttpStatus.CONFLICT,"Revisa la disponibilidad, el tránsito o los bloqueos de la moto.");
 if(armadoPendiente(e.motocicletaId()))throw error(HttpStatus.CONFLICT,"La moto ya tiene un pedido de ensamblaje activo.");
 String mecanico=e.mecanico()==null?"":e.mecanico().trim().toUpperCase(Locale.ROOT);
 if(!mecanicos(actor).contains(mecanico))throw error(HttpStatus.BAD_REQUEST,"Selecciona un mecánico de la lista.");
 Long destinatario=db.query("SELECT m.id_usuario FROM mecanico_taller m JOIN usuario u ON u.id_usuario=m.id_usuario JOIN rol r ON r.id_rol=u.id_rol WHERE m.nombre=? AND m.activo AND u.estado='ACTIVO' AND r.codigo IN ('ALMACEN','ENSAMBLAJE')",(r,n)->r.getLong(1),mecanico).stream().findFirst().orElseThrow(()->error(HttpStatus.CONFLICT,"El mecánico aún no tiene una cuenta vinculada. Administración debe vincularla antes de enviar."));
 String nota=e.observacion()==null?"":e.observacion().trim();if(nota.length()>1000)throw error(HttpStatus.BAD_REQUEST,"La observación admite hasta 1000 caracteres.");
 if(e.reposicionId()!=null){
  if(!Boolean.TRUE.equals(db.queryForObject("SELECT EXISTS(SELECT 1 FROM solicitud_ensamblaje s JOIN solicitud_ensamblaje_estado_actual a ON a.id_solicitud=s.id_solicitud JOIN solicitud_ensamblaje_detalle d ON d.id_solicitud=s.id_solicitud WHERE s.id_solicitud=? AND a.estado IN ('PENDIENTE','EN_PREPARACION') AND lower(d.marca)=lower(?) AND lower(d.modelo)=lower(?) AND lower(d.color)=lower(?))",Boolean.class,e.reposicionId(),m.marca(),m.modelo(),m.color())))throw error(HttpStatus.CONFLICT,"La moto no corresponde a una reposición activa.");
  enviar(e.reposicionId(),actor);
 }
 long id=db.queryForObject("INSERT INTO pedido_armado(id_motocicleta,id_solicitante,mecanico_nombre,observacion,id_reposicion,id_destinatario) SELECT ?,id_usuario,?,?,?,? FROM usuario WHERE nombre_usuario=? RETURNING id_pedido",Long.class,e.motocicletaId(),mecanico,nota,e.reposicionId(),destinatario,actor);
 evento(id,"PENDIENTE",actor);return listar(actor).stream().filter(p->p.id()==id).findFirst().orElseThrow();
 }
 @Transactional public void avanzar(long id,Cambio cambio,String actor){
 if(!Set.of("ADMIN","ALMACEN","ENSAMBLAJE").contains(rol(actor))||!permisos.permitido(actor,"PREPARACION_ACTUALIZAR"))throw error(HttpStatus.FORBIDDEN,"Solo el mecánico asignado puede guardar el avance.");
 acceso(id,actor,true);
 if(cambio==null||cambio.actualizadoEn()==null||cambio.estadoEsperado()==null)throw error(HttpStatus.BAD_REQUEST,"Actualiza el pedido antes de guardar.");
 Long moto=db.queryForObject("SELECT id_motocicleta FROM pedido_armado WHERE id_pedido=?",Long.class,id);
 db.queryForObject("SELECT id_motocicleta FROM motocicleta WHERE id_motocicleta=? FOR UPDATE",Long.class,moto);
 var datos=db.queryForObject("SELECT estado,actualizado_en FROM pedido_armado WHERE id_pedido=? FOR UPDATE",(r,n)->new Object[]{r.getString(1),r.getObject(2,OffsetDateTime.class)},id);
 String actual=(String)datos[0];OffsetDateTime version=(OffsetDateTime)datos[1];String estado=cambio.estado();
 if(!version.toInstant().equals(cambio.actualizadoEn().toInstant())||!actual.equals(cambio.estadoEsperado()))throw error(HttpStatus.CONFLICT,"El pedido cambió. Revisa su estado actual antes de confirmar otra vez.");
 if(!Set.of("PENDIENTE","EN_ESPERA","EN_PROCESO","TERMINADO").contains(actual)||!Set.of("PENDIENTE","EN_PROCESO","TERMINADO").contains(estado==null?"":estado))throw error(HttpStatus.CONFLICT,"Ese estado no se puede cambiar.");
 if(actual.equals(estado))return;
 String motivo=cambio.motivo()==null?"":cambio.motivo().trim();if(motivo.length()>1000)throw error(HttpStatus.BAD_REQUEST,"El motivo admite hasta 1000 caracteres.");
 if(estado.equals("TERMINADO")&&!cambio.confirmarTerminada())throw error(HttpStatus.BAD_REQUEST,"Confirma que esta moto está completamente armada.");
 if((estado.equals("PENDIENTE")||actual.equals("TERMINADO"))&&motivo.isBlank())throw error(HttpStatus.BAD_REQUEST,"Indica por qué queda en espera o por qué corriges el estado.");
 if(actual.equals("TERMINADO")){
 if(Boolean.TRUE.equals(db.queryForObject("SELECT EXISTS(SELECT 1 FROM pedido_armado WHERE id_motocicleta=? AND id_pedido<>? AND estado IN ('PENDIENTE','EN_ESPERA','EN_PROCESO'))",Boolean.class,moto,id)))throw error(HttpStatus.CONFLICT,"La moto ya tiene otro pedido activo. Solicita la revisión de Facturación.");
 if(Boolean.TRUE.equals(db.queryForObject("SELECT EXISTS(SELECT 1 FROM movimiento_motocicleta WHERE id_motocicleta=? AND registrado_en>?) OR EXISTS(SELECT 1 FROM envio_solicitud_motocicleta WHERE id_motocicleta=? AND recibido_en IS NULL)",Boolean.class,moto,version,moto)))throw error(HttpStatus.CONFLICT,"La moto ya fue trasladada o está en tránsito. Coordina la corrección con Facturación.");
 }
 db.update("UPDATE pedido_armado SET estado=?,actualizado_en=clock_timestamp() WHERE id_pedido=?",estado,id);
 String preparacion=switch(estado){case "TERMINADO"->"ARMADA";case "EN_PROCESO"->"EN_ENSAMBLAJE";default->"EN_ESPERA";};
 db.update("INSERT INTO preparacion_motocicleta_evento(id_motocicleta,estado,motivo,id_actor) SELECT ?,?,?,id_usuario FROM usuario WHERE nombre_usuario=?",moto,preparacion,"Pedido #"+id+": "+(motivo.isBlank()?estado:motivo),actor);
 db.update("INSERT INTO pedido_armado_evento(id_pedido,estado,id_actor,motivo) SELECT ?,?,id_usuario,? FROM usuario WHERE nombre_usuario=?",id,estado,motivo,actor);
 }
 private boolean armadoPendiente(long moto){return Boolean.TRUE.equals(db.queryForObject("SELECT EXISTS(SELECT 1 FROM pedido_armado WHERE id_motocicleta=? AND estado IN ('PENDIENTE','EN_ESPERA','EN_PROCESO'))",Boolean.class,moto));}
 private void evento(long id,String estado,String actor){db.update("INSERT INTO pedido_armado_evento(id_pedido,estado,id_actor) SELECT ?,?,id_usuario FROM usuario WHERE nombre_usuario=?",id,estado,actor);}
 public List<Envio> envios(String actor){if("ENSAMBLAJE".equals(rol(actor)))throw error(HttpStatus.FORBIDDEN,"Los mecánicos consultan sus pedidos de ensamblaje, no las reposiciones.");boolean propio="COMERCIAL".equals(rol(actor));if(!propio)lector(actor);return db.query("SELECT s.id_solicitud,s.enviada_almacen_en,u.nombre_usuario FROM solicitud_ensamblaje s LEFT JOIN usuario u ON u.id_usuario=s.id_coordinador WHERE (? OR s.id_solicitante=(SELECT id_usuario FROM usuario WHERE nombre_usuario=?)) ORDER BY s.id_solicitud DESC",(r,n)->new Envio(r.getLong(1),r.getObject(2,OffsetDateTime.class),r.getString(3)),!propio,actor);}
 @Transactional public void enviar(long id,String actor){coordinador(actor);
 String estado=db.query("SELECT e.estado FROM solicitud_ensamblaje s JOIN solicitud_ensamblaje_estado_actual e ON e.id_solicitud=s.id_solicitud WHERE s.id_solicitud=? FOR UPDATE OF s",(r,n)->r.getString(1),id).stream().findFirst().orElseThrow(()->error(HttpStatus.NOT_FOUND,"Reposición no encontrada."));
 if(!Set.of("PENDIENTE","EN_PREPARACION").contains(estado))throw error(HttpStatus.CONFLICT,"Esta reposición ya no admite envío.");
 db.update("UPDATE solicitud_ensamblaje SET enviada_almacen_en=CURRENT_TIMESTAMP,id_coordinador=(SELECT id_usuario FROM usuario WHERE nombre_usuario=?) WHERE id_solicitud=? AND enviada_almacen_en IS NULL",actor,id);
 }
 private ResponseStatusException error(HttpStatus s,String m){return new ResponseStatusException(s,m);}
}
