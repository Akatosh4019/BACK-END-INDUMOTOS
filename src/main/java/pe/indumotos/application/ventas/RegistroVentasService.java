package pe.indumotos.application.ventas;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import pe.indumotos.application.seguridad.PermisoService;

@Service
public class RegistroVentasService {
    public record Datos(String gar,String observacion,String estadoComprobante,String comprobanteActual,
        String fecha,String cliente,BigDecimal precio,String formaPago,String detalle,String telefono,
        String vendedor,String estadoMoto,String regalos,String estadoTramite) {}
    public record Entrada(UUID claveGuardado,long motocicletaId,Long solicitudId,Long tiendaId,Datos datos,boolean pagoVerificado) {}
    public record Unidad(String marca,String modelo,String color,String chasis,String motor,String dua,String itemDua) {}
    public record Registro(long id,long motocicletaId,Long solicitudId,Long ventaId,String registrador,String tienda,
        Datos datos,Unidad moto,String creadoEn,String actualizadoEn) {}
    public record Pagina(List<Registro> items,int pagina,long totalElementos) {}
    private record Cuenta(long id,boolean admin) {}
    private final JdbcTemplate jdbc;
    private final VentasService ventas;
    private final PermisoService permisos;
    private final ObjectMapper json=new ObjectMapper();
    public RegistroVentasService(JdbcTemplate jdbc,VentasService ventas,PermisoService permisos){this.jdbc=jdbc;this.ventas=ventas;this.permisos=permisos;}

    public Pagina listar(String buscar,String desde,String hasta,int pagina,String actor){
        Cuenta c=autorizar(actor);
        if(pagina<0||pagina>100000)throw error(HttpStatus.BAD_REQUEST,"Página no válida.");
        String filtro=texto(buscar,180,false,"búsqueda").toLowerCase(Locale.ROOT);
        LocalDate inicio=diaOpcional(desde),fin=diaOpcional(hasta);
        if(inicio!=null&&fin!=null&&inicio.isAfter(fin))throw error(HttpStatus.BAD_REQUEST,"La fecha inicial debe ser anterior a la final.");
        String where=" FROM registro_venta_comercial r WHERE (? OR r.id_registrador=?) " +
            "AND (?='' OR strpos(lower(r.cliente||' '||(r.moto->>'chasis')),?)>0 OR strpos(lower(r.datos->>'gar'),?)>0 OR strpos(lower(r.datos->>'comprobanteActual'),?)>0) " +
            "AND (?::date IS NULL OR r.fecha>=?::date) AND (?::date IS NULL OR r.fecha<=?::date)";
        Object[] args={c.admin(),c.id(),filtro,filtro,filtro,filtro,inicio,inicio,fin,fin};
        long total=jdbc.queryForObject("SELECT count(*)"+where,Long.class,args);
        List<Object> params=new ArrayList<>(Arrays.asList(args));params.add((long)pagina*10);
        var ids=jdbc.query("SELECT r.id_registro"+where+" ORDER BY r.id_registro DESC LIMIT 10 OFFSET ?",(rs,n)->rs.getLong(1),params.toArray());
        return new Pagina(ids.stream().map(id->leer(id,c)).toList(),pagina,total);
    }

    @Transactional
    public Registro guardar(Long id,Entrada e,String actor){
        Cuenta c=autorizar(actor);
        if(e==null||e.claveGuardado()==null||e.motocicletaId()<=0||e.datos()==null)throw error(HttpStatus.BAD_REQUEST,"Selecciona una moto y completa el registro.");
        Datos d=validar(e.datos());
        var unidades=jdbc.query("SELECT marca,modelo,color,chasis_completo,numero_motor,dua,item_dua FROM motocicleta WHERE id_motocicleta=? FOR UPDATE",
            (rs,n)->new Unidad(rs.getString(1),rs.getString(2),rs.getString(3),rs.getString(4),rs.getString(5),rs.getString(6),rs.getString(7)),e.motocicletaId());
        if(unidades.isEmpty())throw error(HttpStatus.NOT_FOUND,"Moto no encontrada.");
        Registro anterior=null;
        if(id!=null){
            anterior=leer(id,c);
            if(anterior.motocicletaId()!=e.motocicletaId())throw error(HttpStatus.CONFLICT,"El registro pertenece a otra motocicleta.");
            jdbc.queryForObject("SELECT id_registro FROM registro_venta_comercial WHERE id_registro=? FOR UPDATE",Long.class,id);
        }else{
            var repetidos=jdbc.query("SELECT id_registro FROM registro_venta_comercial WHERE clave_guardado=?",(rs,n)->rs.getLong(1),e.claveGuardado());
            if(!repetidos.isEmpty()){
                Registro r=leer(repetidos.getFirst(),c);
                if(r.motocicletaId()==e.motocicletaId()&&r.datos().equals(d))return r;
                throw error(HttpStatus.CONFLICT,"Este envío ya fue guardado. Actualiza la lista antes de continuar.");
            }
        }
        long tienda=anterior==null?ventas.tienda(actor,e.tiendaId()):jdbc.queryForObject("SELECT id_tienda FROM registro_venta_comercial WHERE id_registro=?",Long.class,id);
        Long solicitud=anterior==null?e.solicitudId():anterior.solicitudId();
        if(solicitud!=null&&!Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM solicitud_venta WHERE id_solicitud=? AND id_motocicleta=?)",Boolean.class,solicitud,e.motocicletaId())))
            throw error(HttpStatus.BAD_REQUEST,"La solicitud no corresponde a esta moto.");
        Long venta=anterior==null?null:anterior.ventaId();
        if(venta!=null){
            Datos previo=anterior.datos();
            if(!d.estadoComprobante().equals("FINALIZADO")||!d.gar().equals(previo.gar())||!d.comprobanteActual().equals(previo.comprobanteActual())||d.precio().compareTo(previo.precio())!=0||!d.formaPago().equals(previo.formaPago())||!d.fecha().equals(previo.fecha()))
                throw error(HttpStatus.CONFLICT,"Una venta confirmada conserva comprobante, fecha, precio y pago. Su anulación requiere un procedimiento aparte.");
        }else if(d.estadoComprobante().equals("FINALIZADO")){
            if(!e.pagoVerificado())throw error(HttpStatus.BAD_REQUEST,"Confirma que verificaste el pago y el comprobante fuera del sistema.");
            if(LocalDate.parse(d.fecha()).isAfter(LocalDate.now(ZoneId.of("America/Lima"))))throw error(HttpStatus.BAD_REQUEST,"Una venta realizada no puede tener fecha futura.");
            String comprobante=d.comprobanteActual().isBlank()?d.gar():d.comprobanteActual();
            String referencia="Verificado por "+actor+": "+d.formaPago();
            if(referencia.length()>100)referencia=referencia.substring(0,100);
            if(solicitud!=null){
                String estado=jdbc.queryForObject("SELECT estado FROM solicitud_venta WHERE id_solicitud=?",String.class,solicitud);
                if(!"EN_ATENCION".equals(estado))throw error(HttpStatus.CONFLICT,"La solicitud debe estar abierta por Facturación y sin cancelación pendiente.");
                ventas.registrarDesdeSolicitud(actor,tienda,e.motocicletaId(),referencia,comprobante,d.precio(),solicitud);
            }else ventas.registrar(actor,tienda,e.motocicletaId(),referencia,comprobante,d.precio());
            venta=jdbc.queryForObject("SELECT id_venta FROM venta_motocicleta WHERE id_motocicleta=?",Long.class,e.motocicletaId());
        }
        if(venta==null&&Set.of("ENTREGADO","ENVIADO").contains(d.estadoMoto()))throw error(HttpStatus.BAD_REQUEST,"No marques una moto enviada o entregada sin una venta confirmada.");
        if(venta==null&&Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM venta_motocicleta WHERE id_motocicleta=?)",Boolean.class,e.motocicletaId())))throw error(HttpStatus.CONFLICT,"La motocicleta ya tiene una venta registrada.");
        try{
            if(id==null){id=jdbc.queryForObject("INSERT INTO registro_venta_comercial(clave_guardado,id_motocicleta,id_registrador,id_tienda,id_solicitud,id_venta,fecha,cliente,estado_comprobante,datos,moto) VALUES(?,?,?,?,?,?,?::date,?,?,?::jsonb,?::jsonb) RETURNING id_registro",Long.class,
                e.claveGuardado(),e.motocicletaId(),c.id(),tienda,solicitud,venta,d.fecha(),d.cliente(),d.estadoComprobante(),aJson(d),aJson(unidades.getFirst()));}
            else jdbc.update("UPDATE registro_venta_comercial SET id_venta=?,fecha=?::date,cliente=?,estado_comprobante=?,datos=?::jsonb,moto=?::jsonb,actualizado_en=CURRENT_TIMESTAMP WHERE id_registro=?",venta,d.fecha(),d.cliente(),d.estadoComprobante(),aJson(d),aJson(anterior.ventaId()==null?unidades.getFirst():anterior.moto()),id);
        }catch(DuplicateKeyException ex){throw error(HttpStatus.CONFLICT,"Esta moto ya tiene un registro activo. Abre ese registro desde la lista para continuarlo.");}
        jdbc.update("INSERT INTO bitacora_cambio(entidad,entidad_id,accion,datos_antes,datos_despues,actor) VALUES('registro_venta',?,?,?::jsonb,?::jsonb,?)",id,anterior==null?"INSERT":"UPDATE",anterior==null?null:aJson(anterior.datos()),aJson(d),actor);
        return leer(id,c);
    }
    public Registro detalle(long id,String actor){return leer(id,autorizar(actor));}
    private Registro leer(long id,Cuenta c){
        var rows=jdbc.query("SELECT r.*,u.nombre_usuario,t.nombre AS tienda FROM registro_venta_comercial r JOIN usuario u ON u.id_usuario=r.id_registrador JOIN ubicacion t ON t.id_ubicacion=r.id_tienda WHERE r.id_registro=? AND (? OR r.id_registrador=?)",
            (rs,n)->new Registro(rs.getLong("id_registro"),rs.getLong("id_motocicleta"),rs.getObject("id_solicitud",Long.class),rs.getObject("id_venta",Long.class),rs.getString("nombre_usuario"),rs.getString("tienda"),desdeJson(rs.getString("datos"),Datos.class),desdeJson(rs.getString("moto"),Unidad.class),rs.getString("creado_en"),rs.getString("actualizado_en")),id,c.admin(),c.id());
        if(rows.isEmpty())throw error(HttpStatus.NOT_FOUND,"Registro no encontrado o sin acceso.");return rows.getFirst();
    }
    private Cuenta autorizar(String actor){
        if(!permisos.permitido(actor,"VENTAS_REGISTRAR")||!permisos.permitido(actor,"TIENDA_CONSULTAR"))throw error(HttpStatus.FORBIDDEN,"Solo Facturación y Administración pueden consultar o registrar ventas.");
        return jdbc.queryForObject("SELECT u.id_usuario,r.codigo FROM usuario u JOIN rol r ON r.id_rol=u.id_rol WHERE u.nombre_usuario=? AND u.estado='ACTIVO'",(rs,n)->new Cuenta(rs.getLong(1),rs.getString(2).equals("ADMIN")),actor);
    }
    private Datos validar(Datos d){
        String estado=texto(d.estadoComprobante(),20,true,"estado del comprobante");
        if(!Set.of("EN_PROCESO","FINALIZADO","ANULADO","ANULAR").contains(estado))throw error(HttpStatus.BAD_REQUEST,"Elige un estado válido del comprobante.");
        String entrega=texto(d.estadoMoto(),25,true,"estado de la moto");
        if(!Set.of("ENTREGADO","PENDIENTE_RECOJO","ENVIADO","AGENDADO").contains(entrega))throw error(HttpStatus.BAD_REQUEST,"Elige el estado de entrega de la moto.");
        String tramite=texto(d.estadoTramite(),20,true,"estado de trámite");
        if(!Set.of("PENDIENTE","EN_PROGRESO","FINALIZADO","ELECTRICA").contains(tramite))throw error(HttpStatus.BAD_REQUEST,"Elige un estado de trámite de la lista.");
        if(d.precio()==null||d.precio().signum()<=0||d.precio().scale()>2||d.precio().precision()>12)throw error(HttpStatus.BAD_REQUEST,"Ingresa un precio positivo con hasta dos decimales.");
        String telefono=texto(d.telefono(),30,true,"teléfono");
        if(!telefono.matches("[+()0-9 -]{6,30}"))throw error(HttpStatus.BAD_REQUEST,"Revisa el teléfono del cliente.");
        LocalDate dia=diaOpcional(d.fecha());if(dia==null)throw error(HttpStatus.BAD_REQUEST,"Ingresa la fecha de venta.");
        return new Datos(texto(d.gar(),100,true,"comprobante de origen / GAR"),texto(d.observacion(),1000,false,"observación"),estado,texto(d.comprobanteActual(),100,false,"comprobante actual"),dia.toString(),texto(d.cliente(),180,true,"cliente"),d.precio(),texto(d.formaPago(),120,true,"forma de pago"),texto(d.detalle(),1000,false,"detalle"),telefono,texto(d.vendedor(),100,true,"vendedor"),entrega,texto(d.regalos(),500,false,"regalos"),tramite);
    }
    private LocalDate diaOpcional(String s){if(s==null||s.isBlank())return null;try{return LocalDate.parse(s);}catch(Exception e){throw error(HttpStatus.BAD_REQUEST,"Fecha no válida.");}}
    private static String texto(String s,int max,boolean requerido,String campo){String v=s==null?"":s.trim();if(v.length()>max||(requerido&&v.isBlank()))throw error(HttpStatus.BAD_REQUEST,"Revisa el campo "+campo+".");return v;}
    private String aJson(Object v){try{return json.writeValueAsString(v);}catch(Exception ex){throw new IllegalStateException("No se pudo guardar el registro",ex);}}
    private <T>T desdeJson(String s,Class<T> tipo){try{return json.readValue(s,tipo);}catch(Exception ex){throw new IllegalStateException("No se pudo leer el registro",ex);}}
    private static ResponseStatusException error(HttpStatus s,String m){return new ResponseStatusException(s,m);}
}
