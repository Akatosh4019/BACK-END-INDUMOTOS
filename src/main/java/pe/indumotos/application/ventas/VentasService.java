package pe.indumotos.application.ventas;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import pe.indumotos.application.trabajadores.PoliticaSedes;

@Service
public class VentasService {
    public record Tienda(long id,String nombre,long disponibles,long vendidas) {}
    public record Moto(long id,String chasis,String marca,String modelo,String color) {}
    public record Venta(long id,String chasis,String referenciaPago,String referencia,BigDecimal importe,
        String registrador,OffsetDateTime fecha) {}
    public record Pagina<T>(List<T> items,int pagina,long totalElementos) {}
    private final JdbcTemplate jdbc;
    public VentasService(JdbcTemplate jdbc) { this.jdbc=jdbc; }

    public List<Tienda> compania() {
        return jdbc.query("SELECT t.id_ubicacion,t.nombre,"+
            "(SELECT count(*) FROM motocicleta_ubicacion_actual a WHERE a.id_ubicacion=t.id_ubicacion " +
            "AND NOT EXISTS(SELECT 1 FROM venta_motocicleta v WHERE v.id_motocicleta=a.id_motocicleta) " +
            "AND NOT EXISTS(SELECT 1 FROM envio_solicitud_motocicleta e WHERE e.id_motocicleta=a.id_motocicleta AND e.recibido_en IS NULL) " +
            "AND coalesce((SELECT d.estado FROM disponibilidad_evento d WHERE d.id_motocicleta=a.id_motocicleta " +
            "ORDER BY d.id_evento DESC LIMIT 1),'HABILITADA') <> 'BLOQUEADA' " +
            "AND NOT EXISTS(SELECT 1 FROM diferencia_datos f WHERE f.id_motocicleta=a.id_motocicleta AND f.estado='PENDIENTE')),"+
            "(SELECT count(*) FROM venta_motocicleta v WHERE v.id_tienda=t.id_ubicacion) " +
            "FROM ubicacion t WHERE t.tipo='TIENDA' AND t.activo ORDER BY t.nombre",
            (rs,n)->new Tienda(rs.getLong(1),rs.getString(2),rs.getLong(3),rs.getLong(4)));
    }

    public long tienda(String usuario,Long elegida) {
        var cuenta=jdbc.query("SELECT r.codigo,ut.id_tienda FROM usuario u JOIN rol r ON r.id_rol=u.id_rol " +
            "LEFT JOIN usuario_tienda ut ON ut.id_usuario=u.id_usuario " +
            "WHERE u.nombre_usuario=? AND u.estado='ACTIVO'",
            (rs,n)->new Object[]{rs.getString(1),rs.getObject(2,Long.class)},usuario);
        if(cuenta.isEmpty()) throw error(HttpStatus.FORBIDDEN,"Cuenta inactiva");
        boolean admin="ADMIN".equals(cuenta.getFirst()[0]);
        Long asignada=(Long)cuenta.getFirst()[1];
        if(!admin && asignada==null) throw error(HttpStatus.CONFLICT,"Administración debe asignarte una tienda");
        if(admin && elegida==null) throw error(HttpStatus.BAD_REQUEST,"Elige una tienda");
        if(!admin && elegida!=null && !elegida.equals(asignada) && !Boolean.TRUE.equals(jdbc.queryForObject(
            "SELECT EXISTS(SELECT 1 FROM usuario_sede s JOIN usuario u ON u.id_usuario=s.id_usuario " +
            "WHERE u.nombre_usuario=? AND s.id_ubicacion=?)",Boolean.class,usuario,elegida)))
            throw error(HttpStatus.FORBIDDEN,"No tienes acceso a esa tienda");
        long id=admin?elegida:asignada;
        if(!Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM ubicacion " +
            "WHERE id_ubicacion=? AND tipo='TIENDA' AND activo)",Boolean.class,id)))
            throw error(HttpStatus.BAD_REQUEST,"Tienda no válida");
        return id;
    }

    public Tienda detalle(String usuario,Long elegida) {
        long id=tienda(usuario,elegida);
        return compania().stream().filter(t->t.id()==id).findFirst().orElseThrow();
    }

    @Transactional
    public void asignar(long usuarioId,long tiendaId,String actor) {
        if(!Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM ubicacion " +
            "WHERE id_ubicacion=? AND tipo='TIENDA' AND activo)",Boolean.class,tiendaId)))
            throw error(HttpStatus.BAD_REQUEST,"Tienda no válida");
        // Qué roles trabajan por tienda y cuántas pueden tener lo decide PoliticaSedes.
        String rol=jdbc.query("SELECT r.codigo FROM usuario u JOIN rol r ON r.id_rol=u.id_rol " +
            "WHERE u.id_usuario=? AND u.estado='ACTIVO' FOR UPDATE OF u",rs->rs.next()?rs.getString(1):null,usuarioId);
        if(rol==null || !PoliticaSedes.requiereTienda(rol))
            throw error(HttpStatus.BAD_REQUEST,"Elige una cuenta activa de Comercial, Facturación o Vitrina");
        int n=jdbc.update("INSERT INTO usuario_tienda(id_usuario,id_tienda,id_asignador) " +
            "SELECT ?,?,a.id_usuario FROM usuario a WHERE a.nombre_usuario=? AND a.estado='ACTIVO' " +
            "ON CONFLICT(id_usuario) DO UPDATE SET id_tienda=EXCLUDED.id_tienda," +
            "id_asignador=EXCLUDED.id_asignador,asignada_en=CURRENT_TIMESTAMP",
            usuarioId,tiendaId,actor);
        if(n==0) throw error(HttpStatus.BAD_REQUEST,"No se pudo asignar la tienda");
        // Una cuenta de una sola tienda (Vitrina) cambia de tienda; las demás suman la nueva como principal.
        if(PoliticaSedes.regla(rol).maximo()==1)
            jdbc.update("DELETE FROM usuario_sede WHERE id_usuario=? AND id_ubicacion<>?",usuarioId,tiendaId);
        jdbc.update("UPDATE usuario_sede SET principal=false WHERE id_usuario=? AND id_ubicacion<>?",usuarioId,tiendaId);
        jdbc.update("INSERT INTO usuario_sede(id_usuario,id_ubicacion,principal,id_asignador) " +
            "SELECT ?,?,true,id_usuario FROM usuario WHERE nombre_usuario=? " +
            "ON CONFLICT(id_usuario,id_ubicacion) DO UPDATE SET principal=true",usuarioId,tiendaId,actor);
    }

    public Pagina<Moto> stock(String usuario,Long elegida,int pagina) {
        long id=tienda(usuario,elegida); validarPagina(pagina);
        String from=" FROM motocicleta m JOIN motocicleta_ubicacion_actual a ON a.id_motocicleta=m.id_motocicleta " +
            "WHERE a.id_ubicacion=? AND NOT EXISTS(SELECT 1 FROM venta_motocicleta v WHERE v.id_motocicleta=m.id_motocicleta) " +
            "AND NOT EXISTS(SELECT 1 FROM envio_solicitud_motocicleta e WHERE e.id_motocicleta=m.id_motocicleta AND e.recibido_en IS NULL) " +
            "AND coalesce((SELECT d.estado FROM disponibilidad_evento d WHERE d.id_motocicleta=m.id_motocicleta " +
            "ORDER BY d.id_evento DESC LIMIT 1),'HABILITADA') <> 'BLOQUEADA' " +
            "AND NOT EXISTS(SELECT 1 FROM diferencia_datos f WHERE f.id_motocicleta=m.id_motocicleta AND f.estado='PENDIENTE')";
        long total=jdbc.queryForObject("SELECT count(*)"+from,Long.class,id);
        var items=jdbc.query("SELECT m.id_motocicleta,m.chasis_completo,m.marca,m.modelo,m.color"+from+
            " ORDER BY m.marca,m.modelo,m.chasis_completo LIMIT 10 OFFSET ?",
            (rs,n)->new Moto(rs.getLong(1),rs.getString(2),rs.getString(3),rs.getString(4),rs.getString(5)),
            id,(long)pagina*10);
        return new Pagina<>(items,pagina,total);
    }

    public Pagina<Venta> ventas(String usuario,Long elegida,int pagina) {
        long id=tienda(usuario,elegida); validarPagina(pagina);
        long total=jdbc.queryForObject("SELECT count(*) FROM venta_motocicleta WHERE id_tienda=?",Long.class,id);
        var items=jdbc.query("SELECT v.id_venta,m.chasis_completo,v.referencia_pago,v.referencia_comprobante,v.importe," +
            "u.nombre_usuario,v.vendida_en FROM venta_motocicleta v " +
            "JOIN motocicleta m ON m.id_motocicleta=v.id_motocicleta " +
            "JOIN usuario u ON u.id_usuario=v.id_registrador WHERE v.id_tienda=? " +
            "ORDER BY v.vendida_en DESC,v.id_venta DESC LIMIT 10 OFFSET ?",
            (rs,n)->new Venta(rs.getLong(1),rs.getString(2),rs.getString(3),rs.getString(4),rs.getBigDecimal(5),
                rs.getString(6),rs.getObject(7,OffsetDateTime.class)),id,(long)pagina*10);
        return new Pagina<>(items,pagina,total);
    }

    @Transactional
    public void registrar(String usuario,Long elegida,long motoId,String referenciaPago,String referencia,BigDecimal importe) {
        registrarInterno(usuario,elegida,motoId,referenciaPago,referencia,importe,null);
    }

    @Transactional
    public void registrarDesdeSolicitud(String usuario,Long elegida,long motoId,String referenciaPago,String referencia,BigDecimal importe,long solicitudId) {
        registrarInterno(usuario,elegida,motoId,referenciaPago,referencia,importe,solicitudId);
    }

    private void registrarInterno(String usuario,Long elegida,long motoId,String referenciaPago,String referencia,BigDecimal importe,Long solicitudId) {
        long id=tienda(usuario,elegida);
        if(motoId<=0 || referenciaPago==null || referenciaPago.isBlank() || referenciaPago.trim().length()>100 ||
            referencia==null || referencia.isBlank() || referencia.trim().length()>100 ||
            importe==null || importe.signum()<=0 || importe.scale()>2 || importe.precision()>12)
            throw error(HttpStatus.BAD_REQUEST,"Revisa la moto, confirmación de pago, comprobante e importe");
        if(jdbc.query("SELECT id_motocicleta FROM motocicleta WHERE id_motocicleta=? FOR UPDATE",
            (rs,n)->rs.getLong(1),motoId).isEmpty()) throw error(HttpStatus.NOT_FOUND,"Moto no encontrada");
        // HU-22: una moto con datos en revisión no se ofrece ni se vende hasta resolver la diferencia.
        if(Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM diferencia_datos " +
            "WHERE id_motocicleta=? AND estado='PENDIENTE')",Boolean.class,motoId)))
            throw error(HttpStatus.CONFLICT,"La moto tiene una diferencia de datos en revisión");
        boolean disponible=Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM " +
            "motocicleta_ubicacion_actual a JOIN ubicacion origen ON origen.id_ubicacion=a.id_ubicacion " +
            "WHERE a.id_motocicleta=? AND origen.activo AND (a.id_ubicacion=? OR origen.tipo='ALMACEN') " +
            "AND NOT EXISTS(SELECT 1 FROM venta_motocicleta v WHERE v.id_motocicleta=a.id_motocicleta) " +
            "AND NOT EXISTS(SELECT 1 FROM envio_solicitud_motocicleta e WHERE e.id_motocicleta=a.id_motocicleta AND e.recibido_en IS NULL) " +
            "AND coalesce((SELECT d.estado FROM disponibilidad_evento d WHERE d.id_motocicleta=a.id_motocicleta " +
            "ORDER BY d.id_evento DESC LIMIT 1),'HABILITADA') <> 'BLOQUEADA' " +
            "AND NOT EXISTS(SELECT 1 FROM diferencia_datos f WHERE f.id_motocicleta=a.id_motocicleta AND f.estado='PENDIENTE'))",
            Boolean.class,motoId,id));
        if(!disponible) {
            if(Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM venta_motocicleta WHERE id_motocicleta=?)",Boolean.class,motoId)))
                throw error(HttpStatus.CONFLICT,"Esta moto ya tiene una venta registrada.");
            if(Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM envio_solicitud_motocicleta WHERE id_motocicleta=? AND recibido_en IS NULL)",Boolean.class,motoId)))
                throw error(HttpStatus.CONFLICT,"La moto está en tránsito. Confirma su recepción antes de registrar la venta.");
            throw error(HttpStatus.CONFLICT,"La moto debe estar en un almacén activo o en la tienda autorizada, sin bloqueos.");
        }
        try { jdbc.update("INSERT INTO venta_motocicleta(id_motocicleta,id_tienda,id_registrador,referencia_pago,referencia_comprobante,importe) " +
            "SELECT ?,?,id_usuario,?,?,? FROM usuario WHERE nombre_usuario=? AND estado='ACTIVO'",
            motoId,id,referenciaPago.trim(),referencia.trim(),importe,usuario); }
        catch(DuplicateKeyException ex) { throw error(HttpStatus.CONFLICT,"Moto o comprobante ya registrado"); }
        jdbc.update("INSERT INTO solicitud_venta_evento(id_solicitud,estado,motivo,id_actor) " +
            "SELECT s.id_solicitud,CASE WHEN s.id_solicitud=? THEN 'VENDIDA' ELSE 'RECHAZADA' END," +
            "CASE WHEN s.id_solicitud=? THEN 'Venta registrada con pago y comprobante externos' ELSE 'La unidad fue vendida; esta solicitud no se concretó' END,u.id_usuario FROM solicitud_venta s " +
            "JOIN usuario u ON u.nombre_usuario=? WHERE s.id_motocicleta=? AND s.estado IN ('PENDIENTE','EN_ATENCION','CANCELACION_SOLICITADA')",solicitudId,solicitudId,usuario,motoId);
        jdbc.update("UPDATE solicitud_venta SET estado=CASE WHEN id_solicitud=? THEN 'VENDIDA' ELSE 'RECHAZADA' END,actualizada_en=CURRENT_TIMESTAMP WHERE id_motocicleta=? " +
            "AND estado IN ('PENDIENTE','EN_ATENCION','CANCELACION_SOLICITADA')",solicitudId,motoId);
    }

    private void validarPagina(int pagina) {
        if(pagina<0) throw error(HttpStatus.BAD_REQUEST,"Página no válida");
    }
    private ResponseStatusException error(HttpStatus status,String mensaje) {
        return new ResponseStatusException(status,mensaje);
    }
}
