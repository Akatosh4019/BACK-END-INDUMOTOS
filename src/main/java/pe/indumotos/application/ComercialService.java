package pe.indumotos.application;

import java.math.BigDecimal;
import pe.indumotos.application.inventario.DisponibilidadService;
import pe.indumotos.application.seguridad.PermisoService;
import pe.indumotos.application.ventas.VentasService;
import java.time.OffsetDateTime;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ComercialService {
    public record Pagina<T>(List<T> items,int pagina,long totalElementos) {}
    public record Opcion(String marca,String modelo,String color) {}
    public record Moto(long id,String marca,String modelo,String color,String chasis,String numeroMotor,
        String dua,String itemDua,String ubicacion,String preparacion,String disponibilidad,
        String motivo,boolean puedeSolicitar,boolean solicitudPropiaActiva,boolean armadoPendiente,OffsetDateTime actualizadoEn) {}
    public record Solicitud(long id,long motocicletaId,String solicitante,String responsable,String estado,
        boolean requiereArmado,String observacion,OffsetDateTime creadaEn,OffsetDateTime actualizadaEn,String vistaPor,OffsetDateTime vistaEn,Moto moto) {}
    public record Evento(String estado,String motivo,String actor,OffsetDateTime fecha) {}
    private record Cuenta(long id,String usuario) {}
    private record Cabecera(long id,long motoId,long solicitanteId,String estado) {}
    private final JdbcTemplate jdbc;
    private final DisponibilidadService disponibilidad;
    private final PermisoService permisos;
    private final VentasService ventas;
    public ComercialService(JdbcTemplate jdbc,DisponibilidadService disponibilidad,PermisoService permisos,VentasService ventas) {
        this.jdbc=jdbc;this.disponibilidad=disponibilidad;this.permisos=permisos;this.ventas=ventas;
    }
    public record Mecanico(long id,String nombre) {}
    public record PedidoArmado(long id,long motocicletaId,String mecanico,String estado,OffsetDateTime fecha) {}
    public List<Mecanico> mecanicos() {
        return jdbc.query("SELECT u.id_usuario,u.nombre_completo FROM usuario u JOIN rol r ON r.id_rol=u.id_rol WHERE u.estado='ACTIVO' AND r.estado='ACTIVO' AND r.codigo='ENSAMBLAJE' ORDER BY u.nombre_completo",(rs,n)->new Mecanico(rs.getLong(1),rs.getString(2)));
    }
    @Transactional
    public PedidoArmado pedirArmado(long motoId,long mecanicoId,String observacion,String actor) {
        if(!permisos.permitido(actor,"VENTA_ATENDER"))throw error(HttpStatus.FORBIDDEN,"No puedes solicitar armado.");
        bloquearMoto(motoId);var m=moto(motoId,actor);
        if(!m.puedeSolicitar() || !m.preparacion().equals("EN_CAJA"))throw error(HttpStatus.CONFLICT,"La moto debe estar disponible y confirmada en caja. Actualiza su situación.");
        var mecanico=mecanicos().stream().filter(x->x.id()==mecanicoId).findFirst().orElseThrow(()->error(HttpStatus.BAD_REQUEST,"Selecciona un mecánico activo de Ensamblaje."));
        if(!permisos.permitido(jdbc.queryForObject("SELECT nombre_usuario FROM usuario WHERE id_usuario=?",String.class,mecanicoId),"PREPARACION_ACTUALIZAR"))throw error(HttpStatus.BAD_REQUEST,"El mecánico no tiene permiso de preparación.");
        if(Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM pedido_armado WHERE id_motocicleta=? AND estado IN ('PENDIENTE','EN_ESPERA','EN_PROCESO'))",Boolean.class,motoId)))throw error(HttpStatus.CONFLICT,"Esta moto ya tiene un pedido de armado activo.");
        return jdbc.queryForObject("INSERT INTO pedido_armado(id_motocicleta,id_solicitante,id_mecanico,observacion) VALUES(?,?,?,?) RETURNING id_pedido,creada_en",(rs,n)->new PedidoArmado(rs.getLong(1),motoId,mecanico.nombre(),"PENDIENTE",rs.getObject(2,OffsetDateTime.class)),motoId,cuenta(actor).id(),mecanicoId,texto(observacion,false));
    }
    public List<Opcion> opciones() {
        return jdbc.query("SELECT DISTINCT marca,modelo,color FROM motocicleta ORDER BY marca,modelo,color",
            (rs,n)->new Opcion(rs.getString(1),rs.getString(2),rs.getString(3)));
    }
    public record Sede(long id,String nombre) {}
    public List<Sede> ubicacionesBusqueda() {
        return jdbc.query("SELECT DISTINCT u.id_ubicacion,u.nombre FROM ubicacion u JOIN motocicleta_ubicacion_actual a ON a.id_ubicacion=u.id_ubicacion ORDER BY u.nombre",
            (rs,n)->new Sede(rs.getLong(1),rs.getString(2)));
    }
    public record Imagen(String mime,byte[] bytes) {}
    public Imagen imagen(long motoId) {
        var fotos=jdbc.query("SELECT f.mime,f.contenido FROM motocicleta m JOIN catalogo_modelo c ON lower(btrim(c.marca))=lower(btrim(m.marca)) AND lower(btrim(c.modelo))=lower(btrim(m.modelo)) " +
            "JOIN catalogo_modelo_foto f ON f.id_modelo=c.id_modelo WHERE m.id_motocicleta=? AND (f.color IS NULL OR lower(btrim(f.color))=lower(btrim(m.color))) " +
            "ORDER BY (f.color IS NOT NULL) DESC,f.orden,f.id_foto LIMIT 1",(rs,n)->new Imagen(rs.getString(1),rs.getBytes(2)),motoId);
        if(!fotos.isEmpty())return fotos.getFirst();
        var portada=jdbc.query("SELECT c.imagen_mime,c.imagen_contenido FROM motocicleta m JOIN catalogo_modelo c ON lower(btrim(c.marca))=lower(btrim(m.marca)) AND lower(btrim(c.modelo))=lower(btrim(m.modelo)) " +
            "WHERE m.id_motocicleta=? AND c.imagen_contenido IS NOT NULL",(rs,n)->new Imagen(rs.getString(1),rs.getBytes(2)),motoId);
        if(!portada.isEmpty())return portada.getFirst();
        var datos=jdbc.query("SELECT marca,modelo,color FROM motocicleta WHERE id_motocicleta=?",(rs,n)->new String[]{rs.getString(1),rs.getString(2),rs.getString(3)},motoId);
        if(datos.isEmpty())throw error(HttpStatus.NOT_FOUND,"Moto no encontrada.");
        var m=datos.getFirst();
        return pe.indumotos.application.catalogo.FotosReferenciaCatalogo.buscar(m[0],m[1],m[2])
            .map(bytes->new Imagen(bytes.length>0 && (bytes[0]&0xff)==0x89?"image/png":"image/jpeg",bytes)).orElseThrow(()->error(HttpStatus.NOT_FOUND,"Este modelo todavía no tiene foto."));
    }
    public Pagina<Moto> buscar(String marca,String modelo,String color,String chasis,int pagina,String actor) {
        return buscar(marca,modelo,color,chasis,null,pagina,actor);
    }
    public Pagina<Moto> buscar(String marca,String modelo,String color,String chasis,Long ubicacionId,int pagina,String actor) {
        pagina(pagina);
        String ma=limpiar(marca),mo=limpiar(modelo),co=limpiar(color),ch=limpiar(chasis);
        if(ma.isEmpty() && mo.isEmpty() && co.isEmpty() && ch.isEmpty() && ubicacionId==null)
            throw error(HttpStatus.BAD_REQUEST,"Selecciona un filtro o escribe el chasis para buscar.");
        if(!ch.isEmpty() && ch.length()<4) throw error(HttpStatus.BAD_REQUEST,"Escribe al menos cuatro caracteres del chasis.");
        String where=" FROM motocicleta WHERE (?='' OR lower(marca)=lower(?)) AND (?='' OR lower(modelo)=lower(?)) " +
            "AND (?='' OR lower(color)=lower(?)) AND (?='' OR upper(chasis_completo)=upper(?) OR " +
            "(length(?)=4 AND right(upper(chasis_completo),4)=upper(?)))";
        if(ubicacionId!=null && ubicacionId<=0)throw error(HttpStatus.BAD_REQUEST,"Ubicación no válida.");
        where += " AND (?::bigint IS NULL OR EXISTS(SELECT 1 FROM motocicleta_ubicacion_actual a WHERE a.id_motocicleta=motocicleta.id_motocicleta AND a.id_ubicacion=?))";
        Object[] args={ma,ma,mo,mo,co,co,ch,ch,ch,ch,ubicacionId,ubicacionId};
        long total=jdbc.queryForObject("SELECT count(*)"+where,Long.class,args);
        var parametros=new ArrayList<Object>(Arrays.asList(args));parametros.add((long)pagina*10);
        var ids=jdbc.query("SELECT id_motocicleta"+where+" ORDER BY marca,modelo,chasis_completo LIMIT 10 OFFSET ?",
            (rs,n)->rs.getLong(1),parametros.toArray());
        return new Pagina<>(ids.stream().map(id->moto(id,actor)).toList(),pagina,total);
    }
    public Moto moto(long id,String actor) {
        var d=disponibilidad.consultar(id);
        var datos=jdbc.queryForObject("SELECT numero_motor,dua,item_dua FROM motocicleta WHERE id_motocicleta=?",
            (rs,n)->new String[]{rs.getString(1),rs.getString(2),rs.getString(3)},id);
        String prep=jdbc.query("SELECT estado FROM preparacion_motocicleta_evento WHERE id_motocicleta=? ORDER BY id_evento DESC LIMIT 1",
            (rs,n)->rs.getString(1),id).stream().findFirst().orElse("SIN_CONFIRMAR");
        return new Moto(id,d.marca(),d.modelo(),d.color(),d.chasis(),datos[0],datos[1],datos[2],
            d.ubicacion(),prep,d.estado(),d.motivo(),d.puedeOfrecerse(),tieneSolicitudActiva(id,cuenta(actor).id()),Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM pedido_armado WHERE id_motocicleta=? AND estado IN ('PENDIENTE','EN_ESPERA','EN_PROCESO'))",Boolean.class,id)),d.actualizadoEn());
    }
    @Transactional
    public Solicitud crear(long motoId,boolean requiereArmado,String observacion,String actor) {
        bloquearMoto(motoId);var cuenta=cuenta(actor);var m=moto(motoId,actor);
        if(!m.puedeSolicitar()) throw error(HttpStatus.CONFLICT,"La moto ya no está disponible. Actualiza la búsqueda.");
        if(m.solicitudPropiaActiva()) throw error(HttpStatus.CONFLICT,"Ya tienes una solicitud activa para esta moto. Revisa Mis solicitudes.");
        String nota=texto(observacion,false);
        long id=jdbc.queryForObject("INSERT INTO solicitud_venta(id_motocicleta,id_solicitante,requiere_armado,observacion) VALUES(?,?,?,?) RETURNING id_solicitud",
            Long.class,motoId,cuenta.id(),requiereArmado,nota);
        evento(id,"PENDIENTE","Solicitud enviada a Facturación; no modifica la disponibilidad de la moto.",cuenta.id());
        return detalle(id,actor);
    }
    public Pagina<Solicitud> listar(String vista,String estado,int pagina,String actor) {
        pagina(pagina);var c=cuenta(actor);boolean equipo="equipo".equals(vista);
        if(equipo && !puedeEquipo(actor)) throw error(HttpStatus.FORBIDDEN,"No tienes acceso a la bandeja del equipo.");
        String filtro=limpiar(estado);
        if(!filtro.isEmpty() && !Set.of("PENDIENTE","EN_ATENCION","CANCELACION_SOLICITADA","CANCELADA","RECHAZADA","VENDIDA").contains(filtro))
            throw error(HttpStatus.BAD_REQUEST,"Estado no válido.");
        String where=" FROM solicitud_venta WHERE (? OR id_solicitante=?) AND (?='' OR estado=?)";
        long total=jdbc.queryForObject("SELECT count(*)"+where,Long.class,equipo,c.id(),filtro,filtro);
        var ids=jdbc.query("SELECT id_solicitud"+where+" ORDER BY creada_en DESC,id_solicitud DESC LIMIT 10 OFFSET ?",
            (rs,n)->rs.getLong(1),equipo,c.id(),filtro,filtro,(long)pagina*10);
        return new Pagina<>(ids.stream().map(id->detalle(id,actor)).toList(),pagina,total);
    }
    public Solicitud detalle(long id,String actor) {
        verificarAcceso(id,actor);
        return jdbc.queryForObject("SELECT s.id_solicitud,s.id_motocicleta,u.nombre_usuario,r.nombre_usuario,s.estado,s.requiere_armado,s.observacion,s.creada_en,s.actualizada_en,lector.nombre_usuario,s.vista_en " +
            "FROM solicitud_venta s JOIN usuario u ON u.id_usuario=s.id_solicitante LEFT JOIN usuario r ON r.id_usuario=s.id_responsable LEFT JOIN usuario lector ON lector.id_usuario=s.vista_por WHERE s.id_solicitud=?",
            (rs,n)->new Solicitud(rs.getLong(1),rs.getLong(2),rs.getString(3),rs.getString(4),rs.getString(5),rs.getBoolean(6),rs.getString(7),
                rs.getObject(8,OffsetDateTime.class),rs.getObject(9,OffsetDateTime.class),rs.getString(10),rs.getObject(11,OffsetDateTime.class),moto(rs.getLong(2),actor)),id);
    }
    @Transactional
    public Solicitud marcarVista(long id,String actor) {
        if(!permisos.permitido(actor,"VENTA_ATENDER")) throw error(HttpStatus.FORBIDDEN,"Solo el equipo de Facturación puede registrar la lectura.");
        var s=bloquear(id);var c=cuenta(actor);
        int n=jdbc.update("UPDATE solicitud_venta SET vista_por=?,vista_en=CURRENT_TIMESTAMP WHERE id_solicitud=? AND vista_en IS NULL",c.id(),id);
        if(n>0) {
            if(s.estado().equals("PENDIENTE")) {
                jdbc.update("UPDATE solicitud_venta SET id_responsable=coalesce(id_responsable,?) WHERE id_solicitud=?",c.id(),id);
                cambiar(s,"EN_ATENCION","Solicitud abierta por Facturación; la lectura no confirma venta ni armado.",c.id());
            } else evento(id,"VISTA","Solicitud abierta por Facturación.",c.id());
        }
        return detalle(id,actor);
    }
    public List<Evento> historial(long id,String actor) {
        verificarAcceso(id,actor);
        return jdbc.query("SELECT e.estado,e.motivo,u.nombre_usuario,e.fecha FROM solicitud_venta_evento e JOIN usuario u ON u.id_usuario=e.id_actor WHERE id_solicitud=? ORDER BY id_evento",
            (rs,n)->new Evento(rs.getString(1),rs.getString(2),rs.getString(3),rs.getObject(4,OffsetDateTime.class)),id);
    }
    @Transactional
    public Solicitud editar(long id,boolean requiereArmado,String observacion,String motivo,OffsetDateTime version,String actor) {
        var s=bloquear(id);var c=cuenta(actor);
        if(s.solicitanteId()!=c.id())throw error(HttpStatus.FORBIDDEN,"Solo puedes editar tus solicitudes.");
        if(!s.estado().equals("PENDIENTE"))throw error(HttpStatus.CONFLICT,"Solo puedes editar una solicitud pendiente; Facturación ya pudo comenzar su atención.");
        var actual=detalle(id,actor);
        if(version==null || !version.isEqual(actual.actualizadaEn()))throw error(HttpStatus.CONFLICT,"La solicitud cambió. Ábrela nuevamente antes de editar.");
        String nota=texto(observacion,false),razon=texto(motivo,true);
        jdbc.update("UPDATE solicitud_venta SET requiere_armado=?,observacion=?,actualizada_en=clock_timestamp() WHERE id_solicitud=?",requiereArmado,nota,id);
        evento(id,"EDITADA",razon,c.id());
        return detalle(id,actor);
    }
    @Transactional
    public Solicitud cancelar(long id,String motivo,String actor) {
        var s=bloquear(id);var c=cuenta(actor);
        if(s.solicitanteId()!=c.id()) throw error(HttpStatus.FORBIDDEN,"Solo puedes cancelar tus solicitudes.");
        String siguiente=switch(s.estado()) {
            case "PENDIENTE"->"CANCELADA";
            case "EN_ATENCION"->"CANCELACION_SOLICITADA";
            default->throw error(HttpStatus.CONFLICT,"La solicitud ya no admite cancelación.");
        };
        cambiar(s,siguiente,texto(motivo,true),c.id());return detalle(id,actor);
    }
    @Transactional
    public Solicitud atender(long id,String accion,String motivo,String actor) {
        if(!permisos.permitido(actor,"VENTA_ATENDER")) throw error(HttpStatus.FORBIDDEN,"No puedes atender solicitudes.");
        var s=bloquear(id);var c=cuenta(actor);String nota=texto(motivo,true);
        String siguiente=switch(accion==null?"":accion) {
            case "ATENDER"->{if(!s.estado().equals("PENDIENTE"))throw error(HttpStatus.CONFLICT,"La solicitud ya fue atendida.");yield "EN_ATENCION";}
            case "RECHAZAR"->{if(!Set.of("PENDIENTE","EN_ATENCION").contains(s.estado()))throw error(HttpStatus.CONFLICT,"No se puede rechazar.");yield "RECHAZADA";}
            case "ACEPTAR_CANCELACION"->{if(!s.estado().equals("CANCELACION_SOLICITADA"))throw error(HttpStatus.CONFLICT,"No hay cancelación pendiente.");yield "CANCELADA";}
            case "CONTINUAR"->{if(!s.estado().equals("CANCELACION_SOLICITADA"))throw error(HttpStatus.CONFLICT,"No hay cancelación pendiente.");yield "EN_ATENCION";}
            default->throw error(HttpStatus.BAD_REQUEST,"Acción no válida.");
        };
        jdbc.update("UPDATE solicitud_venta SET id_responsable=? WHERE id_solicitud=?",c.id(),id);
        cambiar(s,siguiente,nota,c.id());return detalle(id,actor);
    }
    @Transactional
    public Solicitud preparar(long id,String estado,String motivo,String actor) {
        if(!permisos.permitido(actor,"PREPARACION_ACTUALIZAR"))throw error(HttpStatus.FORBIDDEN,"No puedes registrar preparación.");
        var s=bloquear(id);if(!s.estado().equals("EN_ATENCION"))throw error(HttpStatus.CONFLICT,"La solicitud debe estar en atención, sin cancelación pendiente.");
        if(!Set.of("EN_CAJA","EN_ESPERA","EN_ENSAMBLAJE","ARMADA").contains(estado==null?"":estado))throw error(HttpStatus.BAD_REQUEST,"Preparación no válida.");
        var c=cuenta(actor);String nota=texto(motivo,true);
        jdbc.update("INSERT INTO preparacion_motocicleta_evento(id_motocicleta,estado,motivo,id_actor) VALUES(?,?,?,?)",s.motoId(),estado,nota,c.id());
        evento(id,estado,nota,c.id());jdbc.update("UPDATE solicitud_venta SET actualizada_en=CURRENT_TIMESTAMP WHERE id_solicitud=?",id);
        return detalle(id,actor);
    }
    @Transactional
    public Solicitud vender(long id,Long tiendaId,String pago,String comprobante,BigDecimal importe,String actor) {
        if(!permisos.permitido(actor,"VENTAS_REGISTRAR"))throw error(HttpStatus.FORBIDDEN,"No puedes registrar ventas.");
        var s=bloquear(id);if(!s.estado().equals("EN_ATENCION"))throw error(HttpStatus.CONFLICT,"La solicitud debe estar en atención.");
        ventas.registrarDesdeSolicitud(actor,tiendaId,s.motoId(),pago,comprobante,importe,id);
        return detalle(id,actor);
    }
    private boolean tieneSolicitudActiva(long motoId,long solicitanteId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM solicitud_venta WHERE id_motocicleta=? AND id_solicitante=? AND estado IN ('PENDIENTE','EN_ATENCION','CANCELACION_SOLICITADA'))",Boolean.class,motoId,solicitanteId));
    }
    private void cambiar(Cabecera s,String estado,String motivo,long actor) {
        jdbc.update("UPDATE solicitud_venta SET estado=?,actualizada_en=CURRENT_TIMESTAMP WHERE id_solicitud=?",estado,s.id());evento(s.id(),estado,motivo,actor);
    }
    private void evento(long id,String estado,String motivo,long actor) {
        jdbc.update("INSERT INTO solicitud_venta_evento(id_solicitud,estado,motivo,id_actor) VALUES(?,?,?,?)",id,estado,motivo,actor);
    }
    private Cabecera bloquear(long id) {
        // Todas las mutaciones toman primero el bloqueo de la moto, igual que la venta y la asignación.
        Long moto=jdbc.query("SELECT id_motocicleta FROM solicitud_venta WHERE id_solicitud=?",(rs,n)->rs.getLong(1),id).stream().findFirst().orElse(null);
        if(moto==null)throw error(HttpStatus.NOT_FOUND,"Solicitud no encontrada.");bloquearMoto(moto);
        return jdbc.queryForObject("SELECT id_solicitud,id_motocicleta,id_solicitante,estado FROM solicitud_venta WHERE id_solicitud=? FOR UPDATE",
            (rs,n)->new Cabecera(rs.getLong(1),rs.getLong(2),rs.getLong(3),rs.getString(4)),id);
    }
    private void bloquearMoto(long id) {
        if(jdbc.query("SELECT id_motocicleta FROM motocicleta WHERE id_motocicleta=? FOR UPDATE",(rs,n)->rs.getLong(1),id).isEmpty())throw error(HttpStatus.NOT_FOUND,"Moto no encontrada.");
    }
    private void verificarAcceso(long id,String actor) {
        Long solicitante=jdbc.query("SELECT id_solicitante FROM solicitud_venta WHERE id_solicitud=?",(rs,n)->rs.getLong(1),id).stream().findFirst().orElse(null);
        if(solicitante==null)throw error(HttpStatus.NOT_FOUND,"Solicitud no encontrada.");
        if(solicitante!=cuenta(actor).id() && !puedeEquipo(actor))throw error(HttpStatus.FORBIDDEN,"Esta solicitud pertenece a otra cuenta.");
    }
    private boolean puedeEquipo(String actor) {return permisos.permitido(actor,"VENTA_ATENDER") || permisos.permitido(actor,"PREPARACION_ACTUALIZAR");}
    private Cuenta cuenta(String actor) {return jdbc.queryForObject("SELECT id_usuario,nombre_usuario FROM usuario WHERE nombre_usuario=? AND estado='ACTIVO'",(rs,n)->new Cuenta(rs.getLong(1),rs.getString(2)),actor);}
    private static String limpiar(String s) {String v=s==null?"":s.trim();if(v.length()>120)throw error(HttpStatus.BAD_REQUEST,"Filtro demasiado largo.");return v;}
    private static void pagina(int p) {if(p<0 || p>100000)throw error(HttpStatus.BAD_REQUEST,"Página no válida.");}
    private static String texto(String s,boolean obligatorio) {String v=s==null?"":s.trim();if(v.length()>1000 || (obligatorio && v.isEmpty()))throw error(HttpStatus.BAD_REQUEST,"Escribe un motivo de hasta 1000 caracteres.");return v;}
    private static ResponseStatusException error(HttpStatus s,String m) {return new ResponseStatusException(s,m);}
}
