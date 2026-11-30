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
import org.springframework.web.server.ResponseStatusException;
import pe.indumotos.shared.domain.ReglaNegocioException;
import org.junit.jupiter.api.function.Executable;
import pe.indumotos.inventario.application.service.DisponibilidadService;
import pe.indumotos.ventas.adapter.out.modulos.DisponibilidadInventarioAdapter;
import pe.indumotos.ventas.adapter.out.modulos.PermisosSeguridadAdapter;
import pe.indumotos.ventas.adapter.out.modulos.PreparacionInventarioAdapter;
import pe.indumotos.ventas.application.service.SolicitudesVentaService;
import pe.indumotos.ventas.application.service.VentasTiendaService;
import pe.indumotos.inventario.application.service.PreparacionMotos;
import pe.indumotos.seguridad.application.service.PermisoService;
import pe.indumotos.seguridad.adapter.out.persistence.JdbcPermisoRepository;
import pe.indumotos.solicitudes.adapter.out.persistence.JdbcAsignacionRepository;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ComercialPostgresTest {
    JdbcTemplate jdbc;TransactionTemplate tx;SolicitudesVentaService servicio;DisponibilidadService disponibilidad;String schema;
    @BeforeAll void preparar() {
        Assumptions.assumeTrue(System.getenv("COMERCIAL_TEST_DB_URL")!=null,"Requiere PostgreSQL de pruebas");
        schema="prueba_comercial_"+UUID.randomUUID().toString().replace("-","");
        var ds=new DriverManagerDataSource(System.getenv("COMERCIAL_TEST_DB_URL")+"?currentSchema="+schema,
            System.getenv("COMERCIAL_TEST_DB_USER"),System.getenv("COMERCIAL_TEST_DB_PASSWORD"));
        Flyway.configure().dataSource(ds).schemas(schema).locations("classpath:db/migration").load().migrate();
        jdbc=new JdbcTemplate(ds);tx=new TransactionTemplate(new DataSourceTransactionManager(ds));
        disponibilidad=new DisponibilidadService(new pe.indumotos.inventario.adapter.out.persistence.JdbcDisponibilidadRepository(jdbc));
        servicio=new SolicitudesVentaService(new JdbcSolicitudVentaRepository(jdbc),new DisponibilidadInventarioAdapter(disponibilidad),
            new PermisosSeguridadAdapter(new PermisoService(new JdbcPermisoRepository(jdbc), actor -> {})),
            new PreparacionInventarioAdapter(new PreparacionMotos(new pe.indumotos.inventario.adapter.out.persistence.JdbcPreparacionRepository(jdbc))),new VentasTiendaService(new JdbcVentaRepository(jdbc)));
    }
    @AfterAll void limpiar(){if(jdbc!=null&&schema.matches("prueba_comercial_[a-f0-9]+"))jdbc.execute("DROP SCHEMA "+schema+" CASCADE");}
    private void caso(java.util.function.LongConsumer prueba) {
        tx.executeWithoutResult(status->{
            for(String[] u:new String[][]{{"sixto","COMERCIAL"},{"otro","COMERCIAL"},{"admin","ADMIN"},{"moises","ENSAMBLAJE"},{"jair","ENSAMBLAJE"}})
                jdbc.update("INSERT INTO usuario(id_rol,nombre_completo,nombre_usuario,clave_hash) SELECT id_rol,?,?,? FROM rol WHERE codigo=?",u[0],u[0],"hash",u[1]);
            long admin=jdbc.queryForObject("SELECT id_usuario FROM usuario WHERE nombre_usuario='admin'",Long.class);
            // Cada trabajador tiene su sede (PoliticaSedes): los vendedores y el mecánico, la Tienda Puruchuco. jair no tiene sede.
            for(String u:new String[]{"sixto","otro","moises"})
                jdbc.update("INSERT INTO usuario_sede(id_usuario,id_ubicacion,principal) SELECT u.id_usuario,t.id_ubicacion,true FROM usuario u, ubicacion t WHERE u.nombre_usuario=? AND t.codigo='PURUCHUCO_TIENDA'",u);
            for(String u:new String[]{"sixto","otro"})
                jdbc.update("INSERT INTO usuario_tienda(id_usuario,id_tienda,id_asignador) SELECT u.id_usuario,t.id_ubicacion,? FROM usuario u, ubicacion t WHERE u.nombre_usuario=? AND t.codigo='PURUCHUCO_TIENDA'",admin,u);
            long llegada=jdbc.queryForObject("INSERT INTO llegada(numero_guia,id_receptor,cantidad_declarada,cantidad_recibida) VALUES('PRUEBA',?,1,1) RETURNING id_llegada",Long.class,admin);
            long moto=jdbc.queryForObject("INSERT INTO motocicleta(id_llegada,marca,modelo,color,chasis_completo,numero_motor,dua,item_dua,id_creador) VALUES(?,'RONCO','CITY','GRIS','PRUEBA00001234','MOTOR','DUA','1',?) RETURNING id_motocicleta",Long.class,llegada,admin);
            long tienda=jdbc.queryForObject("SELECT id_ubicacion FROM ubicacion WHERE codigo='PURUCHUCO_TIENDA'",Long.class);
            jdbc.update("INSERT INTO movimiento_motocicleta(id_motocicleta,tipo,id_destino,id_registrador,ocurrido_en) VALUES(?,'UBICACION',?,?,CURRENT_TIMESTAMP)",moto,tienda,admin);
            try{prueba.accept(moto);}finally{status.setRollbackOnly();}
        });
    }
    @Test void filtrosYPreparacionNoInventada(){caso(id->{
        var r=servicio.buscar("RONCO","CITY","GRIS","",0,"sixto");assertEquals(1,r.totalElementos());
        assertEquals("**** 1234",r.items().getFirst().chasisVista()); // sin chasis completo, motor ni DUA
        assertEquals(id,r.items().getFirst().id());assertEquals("SIN_CONFIRMAR",r.items().getFirst().preparacion());
        assertEquals(1,servicio.buscar("","","","1234",0,"sixto").totalElementos());
        assertEquals(0,servicio.buscar("","","","9999",0,"sixto").totalElementos());
        rechaza(()->servicio.buscar("","","","",0,"sixto"));
    });}
    @Test void solicitudNoReservaInventarioYEvitaDuplicadosPropios(){caso(id->{
        var primera=servicio.crear(id,false,"Cliente interesado","sixto");
        assertTrue(disponibilidad.consultar(id).puedeOfrecerse());
        assertTrue(servicio.buscar("RONCO","","","",0,"sixto").items().getFirst().solicitudPropiaActiva());
        assertFalse(servicio.buscar("RONCO","","","",0,"otro").items().getFirst().solicitudPropiaActiva());
        rechaza(()->servicio.crear(id,false,"","sixto"));
        servicio.crear(id,false,"Otro cliente","otro");
        assertNotNull(new JdbcAsignacionRepository(jdbc).candidata(id));
        long tienda=jdbc.queryForObject("SELECT id_ubicacion FROM ubicacion WHERE codigo='PURUCHUCO_TIENDA'",Long.class);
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
    @Test void cancelacionEnAtencionRequiereRespuesta(){caso(id->{
        var s=servicio.crear(id,true,"Armar","sixto");
        servicio.atender(s.id(),"ATENDER","Revisando","admin");
        assertEquals("CANCELACION_SOLICITADA",servicio.cancelar(s.id(),"Cliente cambió de modelo","sixto").estado());
        assertTrue(disponibilidad.consultar(id).puedeOfrecerse());
        rechaza(()->servicio.preparar(s.id(),"ARMADA","Lista","moises"));
        servicio.atender(s.id(),"ACEPTAR_CANCELACION","Trabajo detenido","admin");assertTrue(disponibilidad.consultar(id).puedeOfrecerse());
    });}
    @Test void preparaPorUnidadYConservaMecanico(){caso(id->{
        var s=servicio.crear(id,true,"","sixto");servicio.atender(s.id(),"ATENDER","Coordinar armado","admin");
        rechaza(()->servicio.preparar(s.id(),"ARMADA","Lista","sixto"));
        // Un mecánico sin sede no ve motos de ninguna sede: no puede preparar.
        rechaza(()->servicio.preparar(s.id(),"ARMADA","Lista","jair"));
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
        rechaza(()->servicio.crear(id,false,"","otro"));
        rechaza(()->servicio.vender(s.id(),tienda,"PAGO-2","BOLETA-2",new BigDecimal("100.00"),"admin"));
        rechaza(()->servicio.cancelar(s.id(),"Error","sixto"));
    });}
    /** La operación se rechaza: por permisos o alcance (servicio) o por una regla del negocio (dominio). */
    private static void rechaza(Executable operacion){
        var error=assertThrows(RuntimeException.class,operacion);
        assertTrue(error instanceof ResponseStatusException||error instanceof ReglaNegocioException,error.toString());
    }
}
