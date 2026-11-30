package pe.indumotos.infrastructure;

import static org.junit.jupiter.api.Assertions.*;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.flywaydb.core.Flyway;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import pe.indumotos.application.ComercialService;
import pe.indumotos.application.inventario.DisponibilidadService;
import pe.indumotos.application.seguridad.PermisoService;
import pe.indumotos.application.ventas.VentasService;
import pe.indumotos.application.ventas.RegistroVentasService;
import pe.indumotos.infrastructure.seguridad.JdbcPermisoRepository;
import pe.indumotos.infrastructure.solicitudes.JdbcAsignacionRepository;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ComercialPostgresTest {
    JdbcTemplate jdbc;TransactionTemplate tx;ComercialService servicio;DisponibilidadService disponibilidad;String schema;
    @BeforeAll void preparar() {
        Assumptions.assumeTrue(System.getenv("COMERCIAL_TEST_DB_URL")!=null,"Requiere PostgreSQL de pruebas");
        schema="prueba_comercial_"+UUID.randomUUID().toString().replace("-","");
        var ds=new DriverManagerDataSource(System.getenv("COMERCIAL_TEST_DB_URL")+"?currentSchema="+schema,
            System.getenv("COMERCIAL_TEST_DB_USER"),System.getenv("COMERCIAL_TEST_DB_PASSWORD"));
        Flyway.configure().dataSource(ds).schemas(schema).locations("classpath:db/migration").load().migrate();
        jdbc=new JdbcTemplate(ds);tx=new TransactionTemplate(new DataSourceTransactionManager(ds));
        disponibilidad=new DisponibilidadService(jdbc);
        servicio=new ComercialService(jdbc,disponibilidad,new PermisoService(new JdbcPermisoRepository(jdbc)),new VentasService(jdbc));
    }
    @AfterAll void limpiar(){if(jdbc!=null&&schema.matches("prueba_comercial_[a-f0-9]+"))jdbc.execute("DROP SCHEMA "+schema+" CASCADE");}
    private void caso(java.util.function.LongConsumer prueba) {
        tx.executeWithoutResult(status->{
            for(String[] u:new String[][]{{"sixto","COMERCIAL"},{"otro","COMERCIAL"},{"admin","ADMIN"},{"moises","ENSAMBLAJE"}})
                jdbc.update("INSERT INTO usuario(id_rol,nombre_completo,nombre_usuario,clave_hash) SELECT id_rol,?,?,? FROM rol WHERE codigo=?",u[0],u[0],"hash",u[1]);
            long admin=jdbc.queryForObject("SELECT id_usuario FROM usuario WHERE nombre_usuario='admin'",Long.class);
            long llegada=jdbc.queryForObject("INSERT INTO llegada(numero_guia,id_receptor,cantidad_declarada,cantidad_recibida) VALUES('PRUEBA',?,1,1) RETURNING id_llegada",Long.class,admin);
            long moto=jdbc.queryForObject("INSERT INTO motocicleta(id_llegada,marca,modelo,color,chasis_completo,numero_motor,dua,item_dua,id_creador) VALUES(?,'RONCO','CITY','GRIS','PRUEBA00001234','MOTOR','DUA','1',?) RETURNING id_motocicleta",Long.class,llegada,admin);
            long tienda=jdbc.queryForObject("SELECT id_ubicacion FROM ubicacion WHERE codigo='PURUCHUCO_TIENDA'",Long.class);
            jdbc.update("INSERT INTO movimiento_motocicleta(id_motocicleta,tipo,id_destino,id_registrador,ocurrido_en) VALUES(?,'UBICACION',?,?,CURRENT_TIMESTAMP)",moto,tienda,admin);
            try{prueba.accept(moto);}finally{status.setRollbackOnly();}
        });
    }
    @Test void referenciasNoInventanRelacionesNiStock(){caso(id->{
        var ref=new pe.indumotos.application.catalogo.ReferenciasMotocicletas(jdbc).listar();
        assertTrue(ref.marcas().contains("WANXIN"));assertTrue(ref.modelos().contains("PARKOUR 200"));
        assertTrue(ref.colores().contains("NEGRO AMARILLO"));
        assertEquals(0,servicio.buscar("RONCO","PARKOUR 200","", "",0,"sixto").totalElementos());
        assertEquals(0,jdbc.queryForObject("SELECT count(*) FROM catalogo_modelo WHERE marca='RONCO' AND modelo='PARKOUR 200'",Integer.class));
        assertEquals(24,jdbc.queryForObject("SELECT count(*) FROM catalogo_motocicleta",Integer.class));
    });}
    @Test void borradorConfirmaCombinacionDeGuiaSinCrearExistencias(){caso(id->{
        long llegada=jdbc.queryForObject("SELECT id_llegada FROM motocicleta WHERE id_motocicleta=?",Long.class,id);
        jdbc.update("UPDATE llegada SET cantidad_recibida=2,cantidad_declarada=2 WHERE id_llegada=?",llegada);
        var registro=new pe.indumotos.application.inventario.RegistroGuia(jdbc,null,null);
        var b=new pe.indumotos.application.inventario.RegistroGuia.Borrador(1,"WANXIN","PARKOUR 200","NEGRO ROJO","CHASISREAL12345","MOTORREAL","DUA","3");
        registro.guardar(llegada,1,b,"admin");
        assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM motocicleta",Integer.class));
        assertEquals(1,registro.consultar(llegada).borradores().size());
        assertTrue(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM catalogo_motocicleta WHERE marca='WANXIN' AND modelo='PARKOUR 200' AND color='NEGRO ROJO')",Boolean.class));
        registro.guardar(llegada,1,b,"admin");
        assertEquals(1,registro.consultar(llegada).borradores().size());
    });}
    @Test void borradorNoReactivaModelosDeshabilitados(){caso(id->{
        long llegada=jdbc.queryForObject("SELECT id_llegada FROM motocicleta WHERE id_motocicleta=?",Long.class,id);
        jdbc.update("UPDATE llegada SET cantidad_recibida=2,cantidad_declarada=2 WHERE id_llegada=?",llegada);
        jdbc.update("UPDATE catalogo_modelo SET activo=false WHERE marca='RONCO' AND modelo='PANTERA 200S'");
        var registro=new pe.indumotos.application.inventario.RegistroGuia(jdbc,null,null);
        var b=new pe.indumotos.application.inventario.RegistroGuia.Borrador(1,"RONCO","PANTERA 200S","NEGRO AMARILLO","CHASISREAL12345","MOTORREAL","DUA","3");
        assertThrows(ResponseStatusException.class,()->registro.guardar(llegada,1,b,"admin"));
        assertTrue(registro.consultar(llegada).borradores().isEmpty());
    });}
    @Test void filtroUbicacionSeAplicaAntesDePaginar(){caso(id->{
        long tienda=jdbc.queryForObject("SELECT id_ubicacion FROM ubicacion WHERE codigo='PURUCHUCO_TIENDA'",Long.class);
        assertEquals(1,servicio.buscar("","","","",tienda,0,"sixto").totalElementos());
        assertEquals(0,servicio.buscar("RONCO","","","",999999L,0,"sixto").totalElementos());
        assertTrue(servicio.ubicacionesBusqueda().stream().anyMatch(u->u.id()==tienda));
    });}
    @Test void edicionSoloPropiaPendienteConVersionYConservaStock(){caso(id->{
        var original=servicio.crear(id,false,"Primera indicación","sixto");
        assertThrows(ResponseStatusException.class,()->servicio.editar(original.id(),true,"Nueva","Corregir",original.actualizadaEn(),"otro"));
        assertThrows(ResponseStatusException.class,()->servicio.editar(original.id(),true,"Nueva","Corregir",null,"sixto"));
        var editada=servicio.editar(original.id(),true,"Necesita armado","Cliente lo pidió",original.actualizadaEn(),"sixto");
        assertTrue(editada.requiereArmado());assertEquals("Necesita armado",editada.observacion());
        assertEquals(original.motocicletaId(),editada.motocicletaId());assertTrue(disponibilidad.consultar(id).puedeOfrecerse());
        assertTrue(servicio.historial(editada.id(),"sixto").stream().anyMatch(e->e.estado().equals("EDITADA")));
        assertThrows(ResponseStatusException.class,()->servicio.editar(original.id(),false,"Obsoleta","Cambiar",original.actualizadaEn(),"sixto"));
        servicio.marcarVista(original.id(),"admin");
        assertThrows(ResponseStatusException.class,()->servicio.editar(editada.id(),false,"Tarde","Cambiar",editada.actualizadaEn(),"sixto"));
    });}
    @Test void fotoSinCargaRespondeSinContenidoYNoInventaImagen(){caso(id->{
        assertNull(servicio.imagen(id));
        var controlador=new pe.indumotos.presentation.ComercialController(servicio);
        assertEquals(204,controlador.imagen(id).getStatusCode().value());assertNull(controlador.imagen(id).getBody());
        assertThrows(ResponseStatusException.class,()->servicio.imagen(99999999));
    });}
    @Test void filtrosYPreparacionNoInventada(){caso(id->{
        var r=servicio.buscar("RONCO","CITY","GRIS","",0,"sixto");assertEquals(1,r.totalElementos());
        assertEquals(id,r.items().getFirst().id());assertEquals("EN_CAJA",r.items().getFirst().preparacion());
        assertEquals(1,servicio.buscar("","","","1234",0,"sixto").totalElementos());
        assertEquals(0,servicio.buscar("","","","9999",0,"sixto").totalElementos());
        assertEquals(1,servicio.buscar("","","","",0,"sixto").totalElementos());
    });}
    @Test void solicitudNoReservaInventarioYEvitaDuplicadosPropios(){caso(id->{
        var primera=servicio.crear(id,false,"Cliente interesado","sixto");
        assertTrue(disponibilidad.consultar(id).puedeOfrecerse());
        assertTrue(servicio.buscar("RONCO","","","",0,"sixto").items().getFirst().solicitudPropiaActiva());
        assertFalse(servicio.buscar("RONCO","","","",0,"otro").items().getFirst().solicitudPropiaActiva());
        assertThrows(ResponseStatusException.class,()->servicio.crear(id,false,"","sixto"));
        servicio.crear(id,false,"Otro cliente","otro");
        assertNotNull(new JdbcAsignacionRepository(jdbc).candidata(id));
        long tienda=jdbc.queryForObject("SELECT id_ubicacion FROM ubicacion WHERE codigo='PURUCHUCO_TIENDA'",Long.class);
        assertEquals(1,new VentasService(jdbc).stock("admin",tienda,0).totalElementos());
        assertEquals(1,new VentasService(jdbc).compania().stream().filter(t->t.id()==tienda).findFirst().orElseThrow().disponibles());
        servicio.cancelar(primera.id(),"Cliente desistió","sixto");
        servicio.crear(id,false,"Cliente nuevo","sixto");
    });}
    @Test void protegePedidosPropiosYCancelaConHistorial(){caso(id->{
        var s=servicio.crear(id,false,"","sixto");
        assertEquals(0,servicio.listar("mis","",0,"otro").totalElementos());
        assertThrows(ResponseStatusException.class,()->servicio.detalle(s.id(),"otro"));
        assertThrows(ResponseStatusException.class,()->servicio.cancelar(s.id(),"Error","otro"));
        assertEquals("CANCELADA",servicio.cancelar(s.id(),"Elegí otra unidad","sixto").estado());
        assertEquals(2,servicio.historial(s.id(),"sixto").size());assertTrue(disponibilidad.consultar(id).puedeOfrecerse());
    });}
    @Test void cancelacionEnAtencionRequiereRespuesta(){caso(id->{
        var s=servicio.crear(id,true,"Armar","sixto");
        servicio.atender(s.id(),"ATENDER","Revisando","admin");
        assertEquals("CANCELACION_SOLICITADA",servicio.cancelar(s.id(),"Cliente cambió de modelo","sixto").estado());
        assertTrue(disponibilidad.consultar(id).puedeOfrecerse());
        assertThrows(ResponseStatusException.class,()->servicio.preparar(s.id(),"ARMADA","Lista","moises"));
        servicio.atender(s.id(),"ACEPTAR_CANCELACION","Trabajo detenido","admin");assertTrue(disponibilidad.consultar(id).puedeOfrecerse());
    });}
    @Test void preparaPorUnidadYConservaMecanico(){caso(id->{
        var s=servicio.crear(id,true,"","sixto");servicio.atender(s.id(),"ATENDER","Coordinar armado","admin");
        assertThrows(ResponseStatusException.class,()->servicio.preparar(s.id(),"ARMADA","Lista","sixto"));
        assertEquals("ARMADA",servicio.preparar(s.id(),"ARMADA","Armado terminado","moises").moto().preparacion());
        assertTrue(servicio.historial(s.id(),"sixto").stream().anyMatch(e->e.actor().equals("moises")&&e.estado().equals("ARMADA")));
    });}
    @Test void ventaCierraPedidoYNoVuelveAOfrecerse(){caso(id->{
        var otra=servicio.crear(id,false,"","otro");
        var s=servicio.crear(id,false,"","sixto");servicio.atender(s.id(),"ATENDER","Verificado","admin");
        long tienda=jdbc.queryForObject("SELECT id_ubicacion FROM ubicacion WHERE codigo='PURUCHUCO_TIENDA'",Long.class);
        assertEquals("VENDIDA",servicio.vender(s.id(),tienda,"PAGO-PRUEBA","BOLETA-PRUEBA",new BigDecimal("100.00"),"admin").estado());
        assertEquals("VENDIDA",disponibilidad.consultar(id).estado());
        assertEquals("RECHAZADA",servicio.detalle(otra.id(),"otro").estado());
        assertThrows(ResponseStatusException.class,()->servicio.crear(id,false,"","otro"));
        assertThrows(ResponseStatusException.class,()->servicio.vender(s.id(),tienda,"PAGO-2","BOLETA-2",new BigDecimal("100.00"),"admin"));
        assertThrows(ResponseStatusException.class,()->servicio.cancelar(s.id(),"Error","sixto"));
    });}
    @Test void lecturaEsAutomaticaIdempotenteYNoReserva(){caso(id->{
        var s=servicio.crear(id,false,"","sixto");
        assertNull(s.vistaEn());
        assertThrows(ResponseStatusException.class,()->servicio.marcarVista(s.id(),"sixto"));
        var vista=servicio.marcarVista(s.id(),"admin");
        assertEquals("admin",vista.vistaPor());assertNotNull(vista.vistaEn());assertEquals("EN_ATENCION",vista.estado());
        assertEquals(vista.vistaEn(),servicio.marcarVista(s.id(),"admin").vistaEn());
        assertEquals(2,servicio.historial(s.id(),"sixto").size());assertTrue(disponibilidad.consultar(id).puedeOfrecerse());
    });}
    @Test void armadoExigeCajaMecanicoAutorizadoYNoDuplica(){caso(id->{
        long mecanico=jdbc.queryForObject("SELECT id_usuario FROM usuario WHERE nombre_usuario='moises'",Long.class);
        jdbc.update("INSERT INTO preparacion_motocicleta_evento(id_motocicleta,estado,motivo,id_actor) SELECT ?,'ARMADA','Ya preparada',id_usuario FROM usuario WHERE nombre_usuario='admin'",id);
        assertThrows(ResponseStatusException.class,()->servicio.pedirArmado(id,mecanico,"","admin"));
        long admin=jdbc.queryForObject("SELECT id_usuario FROM usuario WHERE nombre_usuario='admin'",Long.class);
        jdbc.update("INSERT INTO preparacion_motocicleta_evento(id_motocicleta,estado,motivo,id_actor) VALUES(?,'EN_CAJA','Verificada',?)",id,admin);
        assertThrows(ResponseStatusException.class,()->servicio.pedirArmado(id,mecanico,"","sixto"));
        assertThrows(ResponseStatusException.class,()->servicio.pedirArmado(id,admin,"","admin"));
        var p=servicio.pedirArmado(id,mecanico,"Para cliente","admin");assertEquals("PENDIENTE",p.estado());assertNotNull(p.fecha());
        assertThrows(ResponseStatusException.class,()->servicio.pedirArmado(id,mecanico,"","admin"));
        assertTrue(disponibilidad.consultar(id).puedeOfrecerse());assertEquals("EN_CAJA",servicio.moto(id,"admin").preparacion());
    });}

    private RegistroVentasService registroVentas(){return new RegistroVentasService(jdbc,new VentasService(jdbc),new PermisoService(new JdbcPermisoRepository(jdbc)));}
    private RegistroVentasService.Datos datosVenta(String estado,String cliente){return new RegistroVentasService.Datos("EB01-PRUEBA","",estado,"","2026-01-01",cliente,new BigDecimal("7000.00"),"EFECTIVO","","999888777","SIXTO","PENDIENTE_RECOJO","","PENDIENTE");}
    private RegistroVentasService.Entrada entradaVenta(long moto,UUID clave,RegistroVentasService.Datos datos,boolean verificado){long tienda=jdbc.queryForObject("SELECT id_ubicacion FROM ubicacion WHERE codigo='PURUCHUCO_TIENDA'",Long.class);return new RegistroVentasService.Entrada(clave,moto,null,tienda,datos,verificado);}
    @Test void registroExcelGuardaOpcionalesVaciosYNoVendeEnProceso(){caso(id->{
        var servicio=registroVentas();UUID clave=UUID.randomUUID();var entrada=entradaVenta(id,clave,datosVenta("EN_PROCESO","Cliente ficticio"),false);
        var r=servicio.guardar(null,entrada,"admin");assertNull(r.ventaId());assertEquals("",r.datos().detalle());assertEquals("",r.datos().regalos());assertEquals("",r.datos().observacion());assertEquals("",r.datos().comprobanteActual());
        assertEquals(1,servicio.listar("Cliente ficticio","2026-01-01","2026-01-01",0,"admin").totalElementos());
        assertEquals(1,servicio.listar("PRUEBA00001234","","",0,"admin").totalElementos());
        assertEquals(r.id(),servicio.guardar(null,entrada,"admin").id());assertTrue(disponibilidad.consultar(id).puedeOfrecerse());
        assertThrows(ResponseStatusException.class,()->servicio.listar("","","",0,"sixto"));
    });}
    @Test void registroExcelExigeClienteTelefonoYPrecio(){caso(id->{
        var servicio=registroVentas();assertThrows(ResponseStatusException.class,()->servicio.guardar(null,entradaVenta(id,UUID.randomUUID(),datosVenta("EN_PROCESO",""),false),"admin"));
        var d=datosVenta("EN_PROCESO","Cliente ficticio");var sinTelefono=new RegistroVentasService.Datos(d.gar(),"",d.estadoComprobante(),"",d.fecha(),d.cliente(),d.precio(),d.formaPago(),"","",d.vendedor(),d.estadoMoto(),"",d.estadoTramite());
        assertThrows(ResponseStatusException.class,()->servicio.guardar(null,entradaVenta(id,UUID.randomUUID(),sinTelefono,false),"admin"));
        assertEquals(0,servicio.listar("","","",0,"admin").totalElementos());
    });}
    @Test void finalizarRegistroExcelExigePagoYCambiaSoloLaVenta(){caso(id->{
        var servicio=registroVentas();var datos=datosVenta("FINALIZADO","Cliente ficticio");
        assertThrows(ResponseStatusException.class,()->servicio.guardar(null,entradaVenta(id,UUID.randomUUID(),datos,false),"admin"));
        var r=servicio.guardar(null,entradaVenta(id,UUID.randomUUID(),datos,true),"admin");assertNotNull(r.ventaId());assertEquals("VENDIDA",disponibilidad.consultar(id).estado());
        assertThrows(ResponseStatusException.class,()->servicio.guardar(r.id(),entradaVenta(id,UUID.randomUUID(),datosVenta("ANULADO","Cliente ficticio"),true),"admin"));
        assertEquals("FINALIZADO",servicio.listar("","","",0,"admin").items().getFirst().datos().estadoComprobante());
    });}
    @Test void registroExcelPuedeContinuarseYNoAdmiteDosActivos(){caso(id->{
        var servicio=registroVentas();var r=servicio.guardar(null,entradaVenta(id,UUID.randomUUID(),datosVenta("EN_PROCESO","Cliente ficticio"),false),"admin");
        var terminado=servicio.guardar(r.id(),entradaVenta(id,UUID.randomUUID(),datosVenta("FINALIZADO","Cliente corregido"),true),"admin");assertNotNull(terminado.ventaId());assertEquals("Cliente corregido",terminado.datos().cliente());
        assertEquals(1,servicio.listar("","","",0,"admin").totalElementos());
        assertThrows(ResponseStatusException.class,()->servicio.guardar(null,entradaVenta(id,UUID.randomUUID(),datosVenta("EN_PROCESO","Duplicado"),false),"admin"));
    });}

    @Test void facturacionVendeDesdeAlmacenSinTrasladarNiArmar(){caso(id->{
        long admin=jdbc.queryForObject("SELECT id_usuario FROM usuario WHERE nombre_usuario='admin'",Long.class);
        long almacen=jdbc.queryForObject("SELECT id_ubicacion FROM ubicacion WHERE codigo='PURUCHUCO_ALM'",Long.class);
        long tienda=jdbc.queryForObject("SELECT id_ubicacion FROM ubicacion WHERE codigo='PURUCHUCO_TIENDA'",Long.class);
        long facturador=jdbc.queryForObject("INSERT INTO usuario(id_rol,nombre_completo,nombre_usuario,clave_hash) SELECT id_rol,'Cristian','cristian','hash' FROM rol WHERE codigo='FACTURACION' RETURNING id_usuario",Long.class);
        new VentasService(jdbc).asignar(facturador,tienda,"admin");
        jdbc.update("INSERT INTO movimiento_motocicleta(id_motocicleta,tipo,id_destino,id_registrador,ocurrido_en) VALUES(?,'UBICACION',?,?,CURRENT_TIMESTAMP + INTERVAL '1 second')",id,almacen,admin);
        jdbc.update("INSERT INTO preparacion_motocicleta_evento(id_motocicleta,estado,motivo,id_actor) VALUES(?,'EN_CAJA','Por ensamblar',?)",id,admin);
        var r=registroVentas().guardar(null,entradaVenta(id,UUID.randomUUID(),datosVenta("FINALIZADO","Cliente ficticio"),true),"cristian");
        assertNotNull(r.ventaId());assertEquals("VENDIDA",disponibilidad.consultar(id).estado());
        assertEquals(almacen,jdbc.queryForObject("SELECT id_ubicacion FROM motocicleta_ubicacion_actual WHERE id_motocicleta=?",Long.class,id));
        assertEquals("EN_CAJA",servicio.moto(id,"admin").preparacion());
        assertEquals("PENDIENTE_RECOJO",r.datos().estadoMoto());
        assertThrows(ResponseStatusException.class,()->new VentasService(jdbc).registrar("cristian",null,id,"PAGO-2","EB01-OTRA",new BigDecimal("7000.00")));
    });}

    private pe.indumotos.application.EnsamblajeService ensamblaje(){
        jdbc.update("UPDATE mecanico_taller SET id_usuario=(SELECT id_usuario FROM usuario WHERE nombre_usuario='moises') WHERE nombre IN ('MOISES') AND id_usuario IS NULL");
        return new pe.indumotos.application.EnsamblajeService(jdbc,servicio,new PermisoService(new JdbcPermisoRepository(jdbc)));}
    private void avance(pe.indumotos.application.EnsamblajeService s,long id,String estado,String actor){var p=s.listar("admin").stream().filter(x->x.id()==id).findFirst().orElseThrow();s.avanzar(id,new pe.indumotos.application.EnsamblajeService.Cambio(estado,p.estado(),p.actualizadoEn(),true,"Corrección de prueba"),actor);}
    private void caja(long id){jdbc.update("INSERT INTO preparacion_motocicleta_evento(id_motocicleta,estado,motivo,id_actor) SELECT ?,'EN_CAJA','Unidad de prueba',id_usuario FROM usuario WHERE nombre_usuario='admin'",id);}
    @Test void pedidoEnsamblajeLlegaAAlmacenYActualizaPreparacion(){caso(id->{
        jdbc.update("INSERT INTO usuario(id_rol,nombre_completo,nombre_usuario,clave_hash) SELECT id_rol,'Almacén','almacen','hash' FROM rol WHERE codigo='ALMACEN'");
        var s=ensamblaje();assertThrows(ResponseStatusException.class,()->s.crear(new pe.indumotos.application.EnsamblajeService.Entrada(id,"MOISES","",null),"sixto"));
        caja(id);assertThrows(ResponseStatusException.class,()->s.crear(new pe.indumotos.application.EnsamblajeService.Entrada(id,"NO EXISTE","",null),"admin"));
        var p=s.crear(new pe.indumotos.application.EnsamblajeService.Entrada(id,"MOISES","Preparar para exhibición",null),"admin");
        assertEquals(p.id(),s.listar("moises").getFirst().id());assertEquals("EN_CAJA",servicio.moto(id,"admin").preparacion());
        assertThrows(ResponseStatusException.class,()->s.crear(new pe.indumotos.application.EnsamblajeService.Entrada(id,"JAIR","",null),"admin"));
        avance(s,p.id(),"EN_PROCESO","moises");assertEquals("EN_ENSAMBLAJE",servicio.moto(id,"admin").preparacion());
        avance(s,p.id(),"TERMINADO","moises");assertEquals("ARMADA",servicio.moto(id,"admin").preparacion());assertTrue(disponibilidad.consultar(id).puedeOfrecerse());
        assertThrows(ResponseStatusException.class,()->avance(s,p.id(),"EN_PROCESO","almacen"));
    });}
    @Test void motoVendidaEnCajaPuedeEnsamblarseSinReabrirVenta(){caso(id->{
        caja(id);registroVentas().guardar(null,entradaVenta(id,UUID.randomUUID(),datosVenta("FINALIZADO","Cliente ficticio"),true),"admin");
        var p=ensamblaje().crear(new pe.indumotos.application.EnsamblajeService.Entrada(id,"MOISES","Pendiente de entrega",null),"admin");
        assertNotNull(p);assertEquals("VENDIDA",disponibilidad.consultar(id).estado());
    });}
    @Test void reposicionSeCoordinaAntesDePrepararEnAlmacen(){caso(id->{
        long destino=jdbc.queryForObject("SELECT id_ubicacion FROM ubicacion WHERE codigo='PURUCHUCO_TIENDA'",Long.class);
        long rep=jdbc.queryForObject("INSERT INTO solicitud_ensamblaje(id_solicitante,id_destino) SELECT id_usuario,? FROM usuario WHERE nombre_usuario='sixto' RETURNING id_solicitud",Long.class,destino);
        jdbc.update("INSERT INTO solicitud_ensamblaje_detalle(id_solicitud,marca,modelo,color,cantidad) VALUES(?,'RONCO','CITY','GRIS',1)",rep);
        jdbc.update("INSERT INTO solicitud_ensamblaje_evento(id_solicitud,estado,id_registrador) SELECT ?,'PENDIENTE',id_usuario FROM usuario WHERE nombre_usuario='sixto'",rep);
        assertThrows(ResponseStatusException.class,()->ensamblaje().enviar(rep,"sixto"));
        assertNull(ensamblaje().envios("admin").getFirst().enviadaEn());
        caja(id);ensamblaje().crear(new pe.indumotos.application.EnsamblajeService.Entrada(id,"MOISES","",rep),"admin");
        assertNotNull(ensamblaje().envios("admin").getFirst().enviadaEn());
        assertEquals(rep,ensamblaje().envios("sixto").getFirst().id());assertTrue(ensamblaje().envios("otro").isEmpty());
        jdbc.update("INSERT INTO solicitud_ensamblaje_evento(id_solicitud,estado,id_registrador) SELECT ?,'EN_PREPARACION',id_usuario FROM usuario WHERE nombre_usuario='admin'",rep);
    });}

    @Test void ensamblajeEsPersonalYLecturaNoSignificaArmando(){caso(id->{
        caja(id);var s=ensamblaje();var p=s.crear(new pe.indumotos.application.EnsamblajeService.Entrada(id,"MOISES","Revisar color",null),"admin");
        assertThrows(ResponseStatusException.class,()->s.listar("sixto"));
        jdbc.update("INSERT INTO usuario(id_rol,nombre_completo,nombre_usuario,clave_hash) SELECT id_rol,'Jair','jair','hash' FROM rol WHERE codigo='ENSAMBLAJE'");
        assertTrue(s.listar("jair").isEmpty());assertThrows(ResponseStatusException.class,()->s.ver(p.id(),"jair"));
        assertNull(s.ver(p.id(),"admin").vistoEn());
        var visto=s.ver(p.id(),"moises");assertNotNull(visto.vistoEn());assertEquals("moises",visto.vistoPor());assertEquals("PENDIENTE",visto.estado());
        assertEquals(visto.vistoEn(),s.ver(p.id(),"moises").vistoEn());
        assertEquals(visto.vistoEn(),s.listar("admin").getFirst().vistoEn());
    });}

    @Test void confirmarArmadaNoSeEncadenaPorClicsYPermiteCorregir(){caso(id->{
        caja(id);var s=ensamblaje();var p=s.crear(new pe.indumotos.application.EnsamblajeService.Entrada(id,"MOISES","",null),"admin");
        var antiguo=new pe.indumotos.application.EnsamblajeService.Cambio("EN_PROCESO",p.estado(),p.actualizadoEn(),false,"");
        s.avanzar(p.id(),antiguo,"moises");assertThrows(ResponseStatusException.class,()->s.avanzar(p.id(),antiguo,"moises"));
        var actual=s.listar("moises").getFirst();
        assertThrows(ResponseStatusException.class,()->s.avanzar(p.id(),new pe.indumotos.application.EnsamblajeService.Cambio("TERMINADO",actual.estado(),actual.actualizadoEn(),false,""),"moises"));
        avance(s,p.id(),"TERMINADO","moises");var terminado=s.listar("moises").getFirst();
        assertThrows(ResponseStatusException.class,()->s.avanzar(p.id(),new pe.indumotos.application.EnsamblajeService.Cambio("PENDIENTE",terminado.estado(),terminado.actualizadoEn(),false,""),"moises"));
        s.avanzar(p.id(),new pe.indumotos.application.EnsamblajeService.Cambio("PENDIENTE",terminado.estado(),terminado.actualizadoEn(),false,"Marqué terminada por error"),"moises");
        assertEquals("EN_ESPERA",servicio.moto(id,"admin").preparacion());assertEquals(4,s.historial(p.id(),"moises").size());assertEquals("PENDIENTE",s.listar("moises").getFirst().estado());
    });}

    @Test void inventarioInicialParaTodosLosRolesConBuscador(){caso(id->{
        jdbc.update("INSERT INTO usuario(id_rol,nombre_completo,nombre_usuario,clave_hash) SELECT id_rol,'Cristian','cristian','hash' FROM rol WHERE codigo='FACTURACION'");
        assertEquals(1,servicio.buscar("","","","",0,"cristian").totalElementos());
        assertEquals(1,servicio.buscar("","","","",0,"sixto").totalElementos());
    });}
    @Test void adjuntosSeGuardanConVentaYConservanPermisos(){caso(id->{
        var archivos=new pe.indumotos.application.ventas.AdjuntosVentaService(jdbc,registroVentas());
        var pdf=new org.springframework.mock.web.MockMultipartFile("archivos","pago.pdf","application/pdf","%PDF-1.7\ncomprobante".getBytes());
        var entrada=entradaVenta(id,UUID.randomUUID(),datosVenta("EN_PROCESO","Cliente ficticio"),false);
        var r=archivos.guardar(null,entrada,java.util.List.of(),java.util.List.of(pdf),"admin");
        var lista=archivos.listar(r.id(),"admin");assertEquals(1,lista.size());assertEquals("pago.pdf",lista.getFirst().nombre());
        assertArrayEquals("%PDF-1.7\ncomprobante".getBytes(),archivos.descargar(r.id(),lista.getFirst().id(),"admin").contenido());
        assertThrows(ResponseStatusException.class,()->archivos.listar(r.id(),"sixto"));
        assertThrows(ResponseStatusException.class,()->archivos.guardar(r.id(),entrada,java.util.List.of(999999L),java.util.List.of(),"admin"));
        archivos.guardar(r.id(),entrada,java.util.List.of(lista.getFirst().id()),java.util.List.of(),"admin");assertEquals(1,archivos.listar(r.id(),"admin").size());
        archivos.guardar(r.id(),entrada,java.util.List.of(),java.util.List.of(),"admin");assertTrue(archivos.listar(r.id(),"admin").isEmpty());
    });}
    @Test void adjuntosInvalidosNoCreanVenta(){caso(id->{
        var archivos=new pe.indumotos.application.ventas.AdjuntosVentaService(jdbc,registroVentas());
        var falso=new org.springframework.mock.web.MockMultipartFile("archivos","foto.png","image/png","no es una imagen".getBytes());
        var entrada=entradaVenta(id,UUID.randomUUID(),datosVenta("FINALIZADO","Cliente ficticio"),true);
        assertThrows(ResponseStatusException.class,()->archivos.guardar(null,entrada,java.util.List.of(),java.util.List.of(falso),"admin"));
        assertEquals(0,jdbc.queryForObject("SELECT count(*) FROM registro_venta_comercial",Integer.class));
        assertEquals(0,jdbc.queryForObject("SELECT count(*) FROM venta_motocicleta",Integer.class));
        assertThrows(ResponseStatusException.class,()->archivos.guardar(null,entrada,java.util.List.of(),java.util.List.of(falso,falso,falso,falso,falso),"admin"));
    });}

    @Test void fichaNuevaQuedaEnCajaDisponibleYSePuedeSolicitarEnsamblaje(){caso(id->{
        assertEquals("EN_CAJA",servicio.moto(id,"sixto").preparacion());
        assertTrue(disponibilidad.consultar(id).puedeOfrecerse());
        assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM preparacion_motocicleta_evento WHERE id_motocicleta=?",Integer.class,id));
        jdbc.update("UPDATE motocicleta SET color='ROJO' WHERE id_motocicleta=?",id);
        assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM preparacion_motocicleta_evento WHERE id_motocicleta=?",Integer.class,id));
        var pedido=ensamblaje().crear(new pe.indumotos.application.EnsamblajeService.Entrada(id,"MOISES","",null),"admin");
        assertNotNull(pedido);assertEquals("EN_CAJA",servicio.moto(id,"sixto").preparacion());
    });}

}
