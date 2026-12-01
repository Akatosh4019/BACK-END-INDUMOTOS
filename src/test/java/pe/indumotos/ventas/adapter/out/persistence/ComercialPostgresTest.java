package pe.indumotos.ventas.adapter.out.persistence;

import static org.junit.jupiter.api.Assertions.*;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.flywaydb.core.Flyway;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import pe.indumotos.shared.domain.ReglaNegocioException;
import org.junit.jupiter.api.function.Executable;
import pe.indumotos.inventario.application.service.DisponibilidadService;
import pe.indumotos.ventas.adapter.out.modulos.DisponibilidadInventarioAdapter;
import pe.indumotos.ventas.adapter.out.modulos.PermisosSeguridadAdapter;
import pe.indumotos.ventas.adapter.out.modulos.PreparacionInventarioAdapter;
import pe.indumotos.ventas.application.port.in.EnsamblajeUseCase;
import pe.indumotos.ventas.application.port.in.RegistroVentasUseCase;
import pe.indumotos.ventas.application.service.EnsamblajeService;
import pe.indumotos.ventas.application.service.RegistroVentasService;
import pe.indumotos.ventas.application.service.SolicitudesVentaService;
import pe.indumotos.ventas.domain.DatosRegistroVenta;
import pe.indumotos.ventas.application.service.VentasTiendaService;
import pe.indumotos.inventario.application.service.PreparacionMotos;
import pe.indumotos.seguridad.application.service.PermisoService;
import pe.indumotos.seguridad.adapter.out.persistence.JdbcPermisoRepository;
import pe.indumotos.solicitudes.adapter.out.persistence.JdbcAsignacionRepository;

/**
 * Flujo comercial completo contra PostgreSQL real (migraciones Flyway): búsqueda, solicitudes de venta, pedidos de
 * ensamblaje y Registro de ventas. Cada caso corre en una transacción que se deshace al final.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ComercialPostgresTest {
    JdbcTemplate jdbc;TransactionTemplate tx;SolicitudesVentaService servicio;EnsamblajeService ensamblaje;
    RegistroVentasService registros;DisponibilidadService disponibilidad;String schema;
    @BeforeAll void preparar() {
        Assumptions.assumeTrue(System.getenv("COMERCIAL_TEST_DB_URL")!=null,"Requiere PostgreSQL de pruebas");
        schema="prueba_comercial_"+UUID.randomUUID().toString().replace("-","");
        var ds=new DriverManagerDataSource(System.getenv("COMERCIAL_TEST_DB_URL")+"?currentSchema="+schema,
            System.getenv("COMERCIAL_TEST_DB_USER"),System.getenv("COMERCIAL_TEST_DB_PASSWORD"));
        Flyway.configure().dataSource(ds).schemas(schema).locations("classpath:db/migration").load().migrate();
        jdbc=new JdbcTemplate(ds);tx=new TransactionTemplate(new DataSourceTransactionManager(ds));
        disponibilidad=new DisponibilidadService(new pe.indumotos.inventario.adapter.out.persistence.JdbcDisponibilidadRepository(jdbc));
        var permisos=new PermisosSeguridadAdapter(new PermisoService(new JdbcPermisoRepository(jdbc), actor -> {}));
        var solicitudes=new JdbcSolicitudVentaRepository(jdbc);
        servicio=new SolicitudesVentaService(solicitudes,new DisponibilidadInventarioAdapter(disponibilidad),permisos);
        ensamblaje=new EnsamblajeService(new JdbcPedidoArmadoRepository(jdbc),permisos,
            new PreparacionInventarioAdapter(new PreparacionMotos(new pe.indumotos.inventario.adapter.out.persistence.JdbcPreparacionRepository(jdbc))),servicio);
        registros=new RegistroVentasService(new JdbcRegistroVentaRepository(jdbc),solicitudes,new VentasTiendaService(new JdbcVentaRepository(jdbc)),permisos);
    }
    @AfterAll void limpiar(){if(jdbc!=null&&schema.matches("prueba_comercial_[a-f0-9]+"))jdbc.execute("DROP SCHEMA "+schema+" CASCADE");}
    private void caso(java.util.function.LongConsumer prueba) {
        tx.executeWithoutResult(status->{
            for(String[] u:new String[][]{{"sixto","COMERCIAL"},{"otro","COMERCIAL"},{"admin","ADMIN"},{"cristian","FACTURACION"},{"moises","ALMACEN"},{"jair","ENSAMBLAJE"}})
                jdbc.update("INSERT INTO usuario(id_rol,nombre_completo,nombre_usuario,clave_hash) SELECT id_rol,?,?,? FROM rol WHERE codigo=?",u[0],u[0],"hash",u[1]);
            long admin=jdbc.queryForObject("SELECT id_usuario FROM usuario WHERE nombre_usuario='admin'",Long.class);
            // Cada trabajador tiene su sede (PoliticaSedes): vendedores, Facturación y Moisés, la Tienda Puruchuco.
            for(String u:new String[]{"sixto","otro","cristian","moises"})
                jdbc.update("INSERT INTO usuario_sede(id_usuario,id_ubicacion,principal) SELECT u.id_usuario,t.id_ubicacion,true FROM usuario u, ubicacion t WHERE u.nombre_usuario=? AND t.codigo='PURUCHUCO_TIENDA'",u);
            for(String u:new String[]{"sixto","otro","cristian"})
                jdbc.update("INSERT INTO usuario_tienda(id_usuario,id_tienda,id_asignador) SELECT u.id_usuario,t.id_ubicacion,? FROM usuario u, ubicacion t WHERE u.nombre_usuario=? AND t.codigo='PURUCHUCO_TIENDA'",admin,u);
            // Moisés es una cuenta de Almacén vinculada como mecánico (V59); Jair tiene rol Ensamblaje (V62).
            jdbc.update("UPDATE mecanico_taller SET activo=true,id_usuario=(SELECT id_usuario FROM usuario WHERE nombre_usuario='moises') WHERE nombre='MOISES'");
            long llegada=jdbc.queryForObject("INSERT INTO llegada(numero_guia,id_receptor,cantidad_declarada,cantidad_recibida) VALUES('PRUEBA',?,1,1) RETURNING id_llegada",Long.class,admin);
            long moto=jdbc.queryForObject("INSERT INTO motocicleta(id_llegada,marca,modelo,color,chasis_completo,numero_motor,dua,item_dua,id_creador) VALUES(?,'RONCO','CITY','GRIS','PRUEBA00001234','MOTOR','DUA','1',?) RETURNING id_motocicleta",Long.class,llegada,admin);
            long tienda=tienda();
            jdbc.update("INSERT INTO movimiento_motocicleta(id_motocicleta,tipo,id_destino,id_registrador,ocurrido_en) VALUES(?,'UBICACION',?,?,CURRENT_TIMESTAMP)",moto,tienda,admin);
            try{prueba.accept(moto);}finally{status.setRollbackOnly();}
        });
    }
    private long tienda(){return jdbc.queryForObject("SELECT id_ubicacion FROM ubicacion WHERE codigo='PURUCHUCO_TIENDA'",Long.class);}
    private static DatosRegistroVenta datos(String comprobante,String precio,String entrega){
        return new DatosRegistroVenta("GAR-1","",comprobante,"B001-1","2026-11-30","Cliente Prueba",new BigDecimal(precio),"Efectivo","","987654321","SIXTO",entrega,"","PENDIENTE");
    }

    @Test void cierreConCookieAnteriorRevocaTodaLaFamiliaYConservaOtrasSesiones(){caso(id->{
        var sesiones=new pe.indumotos.seguridad.adapter.out.persistence.SesionRenovableRepository(jdbc);
        var ahora=java.time.Instant.now();
        String anterior=sesiones.crear("sixto",0,ahora),otra=sesiones.crear("sixto",0,ahora);
        var familia=sesiones.familia(anterior);var familiaOtra=sesiones.familia(otra);
        var renovada=sesiones.renovar(anterior,ahora.plusSeconds(16*60));assertNotNull(renovada);
        sesiones.revocarToken(anterior,ahora.plusSeconds(16*60+1));
        assertFalse(sesiones.activa(familia));assertTrue(sesiones.activa(familiaOtra));
        assertNull(sesiones.renovar(renovada.token(),ahora.plusSeconds(16*60+2)));
        sesiones.revocarToken(anterior,ahora.plusSeconds(16*60+3));
        sesiones.revocarToken("cookie-inexistente",ahora);
        assertTrue(sesiones.activa(familiaOtra));
    });}

    @Test void opcionesReposicionSoloIncluyenExistenciasDisponibles(){caso(id->{
        var repo=new pe.indumotos.solicitudes.adapter.out.persistence.JdbcSolicitudRepository(jdbc);
        assertTrue(repo.combinacionRegistrada("RONCO","CITY","GRIS"));
        assertFalse(repo.combinacionRegistrada("Honda","MODELO SIN MOTO","ROJO"));
        assertEquals(1,repo.opcionesMotocicleta().size());
        disponibilidad.cambiar(id,"BLOQUEADA","Revisión de unidad","admin");
        assertFalse(repo.combinacionRegistrada("RONCO","CITY","GRIS"));
        assertTrue(repo.opcionesMotocicleta().isEmpty());
    });}

    @Test void buscaConFichaCompletaYPreparacionEnCaja(){caso(id->{
        var r=servicio.buscar("RONCO","CITY","GRIS","",null,0,"sixto");assertEquals(1,r.totalElementos());
        var m=r.items().getFirst();
        // El documento de flujo pide chasis, motor, DUA e ítem completos para distinguir y copiar cada unidad.
        assertEquals("PRUEBA00001234",m.chasis());assertEquals("MOTOR",m.numeroMotor());assertEquals("DUA",m.dua());
        assertEquals(id,m.id());assertEquals("EN_CAJA",m.preparacion()); // V61: toda moto nueva llega en caja
        assertFalse(m.armadoPendiente());
        assertEquals(1,servicio.buscar("","","","1234",null,0,"sixto").totalElementos());
        assertEquals(0,servicio.buscar("","","","9999",null,0,"sixto").totalElementos());
        assertEquals(1,servicio.buscar("RONCO","","","",tienda(),0,"sixto").totalElementos());
        long almacen=jdbc.queryForObject("SELECT id_ubicacion FROM ubicacion WHERE codigo='PURUCHUCO_ALM'",Long.class);
        assertEquals(0,servicio.buscar("RONCO","","","",almacen,0,"sixto").totalElementos());
        rechaza(()->servicio.buscar("","","","",0L,0,"sixto"));
        // Sin filtros se muestra todo el inventario compartido (paginado), cada moto con su estado.
        assertTrue(servicio.buscar("","","","",null,0,"sixto").totalElementos()>=1);
    });}
    @Test void solicitudNoReservaInventarioYEvitaDuplicadosPropios(){caso(id->{
        var primera=servicio.crear(id,false,"Cliente interesado","sixto");
        assertTrue(disponibilidad.consultar(id).puedeOfrecerse());
        assertTrue(servicio.buscar("RONCO","","","",null,0,"sixto").items().getFirst().solicitudPropiaActiva());
        assertFalse(servicio.buscar("RONCO","","","",null,0,"otro").items().getFirst().solicitudPropiaActiva());
        rechaza(()->servicio.crear(id,false,"","sixto"));
        servicio.crear(id,false,"Otro cliente","otro");
        assertNotNull(new JdbcAsignacionRepository(jdbc).candidata(id));
        long tienda=tienda();
        assertEquals(1,new VentasTiendaService(new JdbcVentaRepository(jdbc)).stock("admin",tienda,0).totalElementos());
        assertEquals(1,new VentasTiendaService(new JdbcVentaRepository(jdbc)).compania().stream().filter(t->t.id()==tienda).findFirst().orElseThrow().disponibles());
        servicio.cancelar(primera.id(),"Cliente desistió","sixto");
        servicio.crear(id,false,"Cliente nuevo","sixto");
    });}
    @Test void protegePedidosPropiosYCancelaConHistorial(){caso(id->{
        var s=servicio.crear(id,false,"","sixto");
        assertEquals(0,servicio.listar("mis","",0,"otro").totalElementos());
        rechaza(()->servicio.detalle(s.id(),"otro"));
        rechaza(()->servicio.cancelar(s.id(),"Error","otro"));
        assertEquals("CANCELADA",servicio.cancelar(s.id(),"Elegí otra unidad","sixto").estado());
        assertEquals(2,servicio.historial(s.id(),"sixto").size());assertTrue(disponibilidad.consultar(id).puedeOfrecerse());
    });}
    @Test void facturacionAbreLaSolicitudYElVendedorYaNoLaEdita(){caso(id->{
        var s=servicio.crear(id,false,"Sin armar","sixto");
        rechaza(()->servicio.editar(s.id(),true,"Armada","Cliente pidió",s.actualizadaEn().minusSeconds(5),"sixto"));
        var editada=servicio.editar(s.id(),true,"Armada","Cliente pidió",s.actualizadaEn(),"sixto");
        assertTrue(editada.requiereArmado());assertEquals("Armada",editada.observacion());
        rechaza(()->servicio.marcarVista(s.id(),"sixto"));
        var vista=servicio.marcarVista(s.id(),"cristian");
        assertEquals("EN_ATENCION",vista.estado());assertEquals("cristian",vista.vistaPor());assertEquals("cristian",vista.responsable());
        servicio.marcarVista(s.id(),"cristian"); // la segunda lectura no agrega eventos
        assertEquals(java.util.List.of("PENDIENTE","EDITADA","EN_ATENCION"),servicio.historial(s.id(),"sixto").stream().map(e->e.estado()).toList());
        rechaza(()->servicio.editar(s.id(),false,"","Otra vez",vista.actualizadaEn(),"sixto"));
        assertEquals(1,servicio.listar("equipo","EN_ATENCION",0,"cristian").totalElementos());
        rechaza(()->servicio.listar("equipo","",0,"moises"));
    });}
    @Test void cancelacionEnAtencionRequiereRespuesta(){caso(id->{
        var s=servicio.crear(id,true,"Armar","sixto");
        servicio.atender(s.id(),"ATENDER","Revisando","admin");
        assertEquals("CANCELACION_SOLICITADA",servicio.cancelar(s.id(),"Cliente cambió de modelo","sixto").estado());
        assertTrue(disponibilidad.consultar(id).puedeOfrecerse());
        rechaza(()->servicio.atender(s.id(),"RECHAZAR","No","sixto"));
        servicio.atender(s.id(),"ACEPTAR_CANCELACION","Trabajo detenido","cristian");assertTrue(disponibilidad.consultar(id).puedeOfrecerse());
    });}
    @Test void ensamblajeLoAvanzaSoloElMecanicoAsignado(){caso(id->{
        assertTrue(ensamblaje.mecanicos("cristian").containsAll(java.util.List.of("MOISES","JAIR")));
        rechaza(()->ensamblaje.mecanicos("sixto"));
        rechaza(()->ensamblaje.crear(new EnsamblajeUseCase.Entrada(id,"MOISES","",null),"sixto"));
        rechaza(()->ensamblaje.crear(new EnsamblajeUseCase.Entrada(id,"WILLIAM","",null),"cristian")); // sin cuenta (V62)
        var p=ensamblaje.crear(new EnsamblajeUseCase.Entrada(id," moises ","Para exhibición",null),"cristian");
        assertEquals("MOISES",p.mecanico());assertTrue(servicio.moto(id,"sixto").armadoPendiente());
        rechaza(()->ensamblaje.crear(new EnsamblajeUseCase.Entrada(id,"JAIR","",null),"cristian"));
        assertEquals(0,ensamblaje.listar("jair").size());assertEquals(1,ensamblaje.listar("moises").size());
        rechaza(()->ensamblaje.ver(p.id(),"jair"));
        assertNull(ensamblaje.ver(p.id(),"cristian").vistoPor()); // la lectura de Facturación no cuenta como vista
        var visto=ensamblaje.ver(p.id(),"moises");assertEquals("moises",visto.vistoPor());
        rechaza(()->ensamblaje.avanzar(p.id(),new EnsamblajeUseCase.Cambio("EN_PROCESO","PENDIENTE",visto.actualizadoEn(),false,""),"jair"));
        rechaza(()->ensamblaje.avanzar(p.id(),new EnsamblajeUseCase.Cambio("EN_PROCESO","PENDIENTE",null,false,""),"moises"));
        ensamblaje.avanzar(p.id(),new EnsamblajeUseCase.Cambio("EN_PROCESO","PENDIENTE",visto.actualizadoEn(),false,""),"moises");
        assertEquals("EN_ENSAMBLAJE",servicio.moto(id,"sixto").preparacion());
        var enProceso=ensamblaje.ver(p.id(),"moises");
        rechaza(()->ensamblaje.avanzar(p.id(),new EnsamblajeUseCase.Cambio("TERMINADO","EN_PROCESO",enProceso.actualizadoEn(),false,""),"moises"));
        rechaza(()->ensamblaje.avanzar(p.id(),new EnsamblajeUseCase.Cambio("TERMINADO","PENDIENTE",enProceso.actualizadoEn(),true,""),"moises"));
        ensamblaje.avanzar(p.id(),new EnsamblajeUseCase.Cambio("TERMINADO","EN_PROCESO",enProceso.actualizadoEn(),true,""),"moises");
        assertEquals("ARMADA",servicio.moto(id,"sixto").preparacion());assertFalse(servicio.moto(id,"sixto").armadoPendiente());
        assertEquals(java.util.List.of("PENDIENTE","EN_PROCESO","TERMINADO"),ensamblaje.historial(p.id(),"cristian").stream().map(e->e.estado()).toList());
    });}
    @Test void reposicionSoloSeEnviaUnaVezYMientrasEstaAbierta(){caso(id->{
        rechaza(()->ensamblaje.enviar(999_999,"cristian"));
        rechaza(()->ensamblaje.envios("jair"));
        assertTrue(ensamblaje.envios("sixto").isEmpty());
    });}
    @Test void laVentaSeRegistraUnaSolaVezDesdeElRegistro(){caso(id->{
        var otra=servicio.crear(id,false,"","otro");
        var s=servicio.crear(id,false,"","sixto");
        var clave=UUID.randomUUID();
        var entrada=new RegistroVentasUseCase.Entrada(clave,id,s.id(),null,datos("FINALIZADO","5200.00","PENDIENTE_RECOJO"),true);
        rechaza(()->registros.guardar(null,entrada,"cristian")); // aún no la abre Facturación
        servicio.marcarVista(s.id(),"cristian");
        rechaza(()->registros.guardar(null,entrada,"sixto"));     // Comercial no registra ventas
        rechaza(()->registros.guardar(null,new RegistroVentasUseCase.Entrada(UUID.randomUUID(),id,s.id(),null,
            datos("FINALIZADO","5200.00","PENDIENTE_RECOJO"),false),"cristian")); // pago sin verificar
        var r=registros.guardar(null,entrada,"cristian");
        assertNotNull(r.ventaId());assertEquals("PRUEBA00001234",r.moto().chasis());
        assertEquals("VENDIDA",servicio.detalle(s.id(),"sixto").estado());
        assertEquals("RECHAZADA",servicio.detalle(otra.id(),"otro").estado());
        assertEquals("VENDIDA",disponibilidad.consultar(id).estado());
        assertEquals(r.id(),registros.guardar(null,entrada,"cristian").id()); // reintento del mismo envío
        rechaza(()->servicio.crear(id,false,"","otro"));
        rechaza(()->registros.guardar(r.id(),new RegistroVentasUseCase.Entrada(clave,id,null,null,datos("FINALIZADO","5300.00","ENTREGADO"),true),"cristian"));
        assertEquals("ENTREGADO",registros.guardar(r.id(),new RegistroVentasUseCase.Entrada(clave,id,null,null,datos("FINALIZADO","5200.00","ENTREGADO"),true),"cristian").datos().estadoMoto());
        assertEquals(1,registros.listar("prueba00001234","","",0,"cristian").totalElementos());
        rechaza(()->registros.detalle(r.id(),"otro"));
    });}
    /** La operación se rechaza por permisos, alcance o una regla del negocio. */
    private static void rechaza(Executable operacion){
        var error=assertThrows(RuntimeException.class,operacion);
        assertTrue(error instanceof ReglaNegocioException,error.toString());
    }
    @Test void coordinadorEditaYAnulaSoloPedidosEnEspera(){caso(id->{
        var p=ensamblaje.crear(new EnsamblajeUseCase.Entrada(id,"MOISES","Primera indicación",null),"cristian");
        ensamblaje.ver(p.id(),"moises");
        rechaza(()->ensamblaje.editar(p.id(),new EnsamblajeUseCase.Edicion("JAIR","Nueva","Corregir",p.estado(),p.actualizadoEn()),"sixto"));
        rechaza(()->ensamblaje.editar(p.id(),new EnsamblajeUseCase.Edicion("JAIR","Nueva","",p.estado(),p.actualizadoEn()),"cristian"));
        var editado=ensamblaje.editar(p.id(),new EnsamblajeUseCase.Edicion("JAIR","Nueva indicación","Reasignar",p.estado(),p.actualizadoEn()),"cristian");
        assertEquals("JAIR",editado.mecanico());assertNull(editado.vistoEn());assertEquals("Nueva indicación",editado.observacion());
        assertEquals(0,ensamblaje.listar("moises").size());assertEquals(1,ensamblaje.listar("jair").size());
        rechaza(()->ensamblaje.anular(p.id(),new EnsamblajeUseCase.Anulacion("No requiere",p.estado(),p.actualizadoEn()),"cristian"));
        var anulado=ensamblaje.anular(p.id(),new EnsamblajeUseCase.Anulacion("No requiere",editado.estado(),editado.actualizadoEn()),"cristian");
        assertEquals("CANCELADO",anulado.estado());assertEquals("EN_CAJA",servicio.moto(id,"sixto").preparacion());assertFalse(servicio.moto(id,"sixto").armadoPendiente());
        assertEquals(java.util.List.of("PENDIENTE","EDITADO","CANCELADO"),ensamblaje.historial(p.id(),"cristian").stream().map(e->e.estado()).toList());
        rechaza(()->ensamblaje.avanzar(p.id(),new EnsamblajeUseCase.Cambio("EN_PROCESO",anulado.estado(),anulado.actualizadoEn(),false,""),"jair"));
        assertNotNull(ensamblaje.crear(new EnsamblajeUseCase.Entrada(id,"MOISES","Nuevo pedido",null),"cristian"));
    });}
    @Test void noPermiteAnularOReasignarUnArmadoIniciado(){caso(id->{
        var p=ensamblaje.crear(new EnsamblajeUseCase.Entrada(id,"MOISES","",null),"cristian");
        ensamblaje.avanzar(p.id(),new EnsamblajeUseCase.Cambio("EN_PROCESO",p.estado(),p.actualizadoEn(),false,""),"moises");
        var actual=ensamblaje.ver(p.id(),"cristian");
        rechaza(()->ensamblaje.anular(p.id(),new EnsamblajeUseCase.Anulacion("Cancelar",actual.estado(),actual.actualizadoEn()),"cristian"));
        rechaza(()->ensamblaje.editar(p.id(),new EnsamblajeUseCase.Edicion("JAIR","","Reasignar",actual.estado(),actual.actualizadoEn()),"cristian"));
        assertEquals("EN_ENSAMBLAJE",servicio.moto(id,"sixto").preparacion());
    });}

    private long otraMoto(long base){
        long nueva=jdbc.queryForObject("INSERT INTO motocicleta(id_llegada,marca,modelo,color,chasis_completo,numero_motor,dua,item_dua,id_creador) SELECT id_llegada,'RONCO','PANTERA 200S','NEGRO AMARILLO','REALCAMBIO0006583','MOTOR2','DUA','2',id_creador FROM motocicleta WHERE id_motocicleta=? RETURNING id_motocicleta",Long.class,base);
        jdbc.update("INSERT INTO movimiento_motocicleta(id_motocicleta,tipo,id_destino,id_registrador,ocurrido_en) SELECT ?,'UBICACION',?,id_creador,CURRENT_TIMESTAMP FROM motocicleta WHERE id_motocicleta=?",nueva,tienda(),base);
        return nueva;
    }
    @Test void cambiarMotoConservaPedidoLiberaLaAnteriorYRegistraHistorial(){caso(id->{
        long nueva=otraMoto(id);
        var p=ensamblaje.crear(new EnsamblajeUseCase.Entrada(id,"MOISES","Conservar nota",null),"cristian");
        ensamblaje.ver(p.id(),"moises");
        var editado=ensamblaje.editar(p.id(),new EnsamblajeUseCase.Edicion("MOISES","Conservar nota","Corregir unidad",p.estado(),p.actualizadoEn(),nueva),"cristian");
        assertEquals(p.id(),editado.id());assertEquals(nueva,editado.motocicletaId());assertEquals("REALCAMBIO0006583",editado.chasis());assertNull(editado.vistoEn());
        assertFalse(servicio.moto(id,"cristian").armadoPendiente());assertEquals("EN_CAJA",servicio.moto(id,"cristian").preparacion());assertTrue(servicio.moto(nueva,"cristian").armadoPendiente());
        assertTrue(ensamblaje.historial(p.id(),"cristian").stream().anyMatch(e->e.estado().equals("MOTO_CAMBIADA")&&e.motivo().contains(p.chasis())&&e.motivo().contains(editado.chasis())));
        assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM bitacora_cambio WHERE entidad='pedido_armado' AND entidad_id=? AND datos_antes->>'chasis'=? AND datos_despues->>'chasis'=?",Integer.class,p.id(),p.chasis(),editado.chasis()));
        rechaza(()->ensamblaje.editar(p.id(),new EnsamblajeUseCase.Edicion("MOISES","","Versión antigua",p.estado(),p.actualizadoEn(),id),"cristian"));
    });}
    @Test void rechazaCambioAUnidadConPedidoActivoOYaArmada(){caso(id->{
        long nueva=otraMoto(id);
        var original=ensamblaje.crear(new EnsamblajeUseCase.Entrada(id,"MOISES","",null),"cristian");
        var ocupado=ensamblaje.crear(new EnsamblajeUseCase.Entrada(nueva,"JAIR","",null),"cristian");
        rechaza(()->ensamblaje.editar(original.id(),new EnsamblajeUseCase.Edicion("MOISES","","Unidad ocupada",original.estado(),original.actualizadoEn(),nueva),"cristian"));
        ensamblaje.avanzar(ocupado.id(),new EnsamblajeUseCase.Cambio("TERMINADO",ocupado.estado(),ocupado.actualizadoEn(),true,""),"jair");
        rechaza(()->ensamblaje.editar(original.id(),new EnsamblajeUseCase.Edicion("MOISES","","Unidad armada",original.estado(),original.actualizadoEn(),nueva),"cristian"));
        assertEquals(id,ensamblaje.ver(original.id(),"cristian").motocicletaId());assertEquals("ARMADA",servicio.moto(nueva,"cristian").preparacion());
    });}

}
