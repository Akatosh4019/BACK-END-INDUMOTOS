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
import pe.indumotos.application.EnsamblajeService;
import pe.indumotos.application.catalogo.ReferenciasMotocicletas;
import pe.indumotos.application.inventario.DisponibilidadService;
import pe.indumotos.application.inventario.PreparacionMotos;
import pe.indumotos.application.inventario.RegistroGuia;
import pe.indumotos.application.seguridad.PermisoService;
import pe.indumotos.application.ventas.RegistroVentasService;
import pe.indumotos.application.ventas.ReportesService;
import pe.indumotos.application.ventas.VentasService;
import pe.indumotos.application.ventas.solicitudes.SolicitudesVenta;
import pe.indumotos.infrastructure.seguridad.JdbcPermisoRepository;

/**
 * Registro de ventas, pedidos de ensamblaje, lectura de solicitudes y referencias del catálogo
 * (funcionalidades de la rama de Greysi, adaptadas al módulo de ventas actual). Usa un esquema temporal
 * de PostgreSQL que se elimina al terminar: COMERCIAL_TEST_DB_URL, COMERCIAL_TEST_DB_USER y COMERCIAL_TEST_DB_PASSWORD.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class VentasEnsamblajePostgresTest {
    JdbcTemplate jdbc; TransactionTemplate tx; SolicitudesVenta servicio; DisponibilidadService disponibilidad; String schema;

    @BeforeAll void preparar() {
        Assumptions.assumeTrue(System.getenv("COMERCIAL_TEST_DB_URL") != null, "Requiere PostgreSQL de pruebas");
        schema = "prueba_comercial_" + UUID.randomUUID().toString().replace("-", "");
        var ds = new DriverManagerDataSource(System.getenv("COMERCIAL_TEST_DB_URL") + "?currentSchema=" + schema,
            System.getenv("COMERCIAL_TEST_DB_USER"), System.getenv("COMERCIAL_TEST_DB_PASSWORD"));
        Flyway.configure().dataSource(ds).schemas(schema).locations("classpath:db/migration").load().migrate();
        jdbc = new JdbcTemplate(ds); tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
        disponibilidad = new DisponibilidadService(jdbc);
        servicio = new SolicitudesVenta(jdbc, disponibilidad, permisos(), new VentasService(jdbc), new PreparacionMotos(jdbc));
    }

    @AfterAll void limpiar() { if (jdbc != null && schema.matches("prueba_comercial_[a-f0-9]+")) jdbc.execute("DROP SCHEMA " + schema + " CASCADE"); }

    private PermisoService permisos() { return new PermisoService(new JdbcPermisoRepository(jdbc)); }

    private void caso(java.util.function.LongConsumer prueba) {
        tx.executeWithoutResult(status -> {
            for (String[] u : new String[][]{{"sixto", "COMERCIAL"}, {"otro", "COMERCIAL"}, {"admin", "ADMIN"}, {"moises", "ENSAMBLAJE"}})
                jdbc.update("INSERT INTO usuario(id_rol,nombre_completo,nombre_usuario,clave_hash) SELECT id_rol,?,?,? FROM rol WHERE codigo=?", u[0], u[0], "hash", u[1]);
            long admin = jdbc.queryForObject("SELECT id_usuario FROM usuario WHERE nombre_usuario='admin'", Long.class);
            long llegada = jdbc.queryForObject("INSERT INTO llegada(numero_guia,id_receptor,cantidad_declarada,cantidad_recibida) VALUES('PRUEBA',?,1,1) RETURNING id_llegada", Long.class, admin);
            long moto = jdbc.queryForObject("INSERT INTO motocicleta(id_llegada,marca,modelo,color,chasis_completo,numero_motor,dua,item_dua,id_creador) VALUES(?,'RONCO','CITY','GRIS','PRUEBA00001234','MOTOR','DUA','1',?) RETURNING id_motocicleta", Long.class, llegada, admin);
            long tienda = jdbc.queryForObject("SELECT id_ubicacion FROM ubicacion WHERE codigo='PURUCHUCO_TIENDA'", Long.class);
            jdbc.update("INSERT INTO movimiento_motocicleta(id_motocicleta,tipo,id_destino,id_registrador,ocurrido_en) VALUES(?,'UBICACION',?,?,CURRENT_TIMESTAMP)", moto, tienda, admin);
            jdbc.update("INSERT INTO usuario_sede(id_usuario,id_ubicacion,principal,id_asignador) SELECT id_usuario,?,true,? FROM usuario WHERE nombre_usuario='moises'", tienda, admin);
            try { prueba.accept(moto); } finally { status.setRollbackOnly(); }
        });
    }

    // ---------------------------------------------------------------- Referencias y catálogo

    @Test void referenciasNoInventanRelacionesNiStock() { caso(id -> {
        var ref = new ReferenciasMotocicletas(jdbc).listar();
        assertTrue(ref.marcas().contains("WANXIN")); assertTrue(ref.colores().contains("NEGRO AMARILLO"));
        assertEquals(0, servicio.buscar("RONCO", "PANTERA 200S", "", "", 0, "sixto").totalElementos(), "una referencia no crea motos");
    }); }

    @Test void laGuiaNoCreaCombinacionesQueNoEstanEnElCatalogo() { caso(id -> {
        long llegada = jdbc.queryForObject("SELECT id_llegada FROM motocicleta WHERE id_motocicleta=?", Long.class, id);
        jdbc.update("UPDATE llegada SET cantidad_recibida=2,cantidad_declarada=2 WHERE id_llegada=?", llegada);
        var registro = new RegistroGuia(jdbc, null, null);
        var nueva = new RegistroGuia.Borrador(1, "WANXIN", "PARKOUR 200", "NEGRO ROJO", "CHASISREAL12345", "MOTORREAL", "DUA", "3");
        assertThrows(ResponseStatusException.class, () -> registro.guardar(llegada, 1, nueva, "admin"));
        assertFalse(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM catalogo_motocicleta WHERE marca='WANXIN' AND modelo='PARKOUR 200')", Boolean.class));
    }); }

    @Test void laGuiaNoRegistraUnModeloDesactivado() { caso(id -> {
        long llegada = jdbc.queryForObject("SELECT id_llegada FROM motocicleta WHERE id_motocicleta=?", Long.class, id);
        jdbc.update("UPDATE llegada SET cantidad_recibida=2,cantidad_declarada=2 WHERE id_llegada=?", llegada);
        jdbc.update("UPDATE catalogo_modelo SET activo=false WHERE marca='RONCO' AND modelo='PANTERA 200S'");
        var registro = new RegistroGuia(jdbc, null, null);
        var b = new RegistroGuia.Borrador(1, "RONCO", "PANTERA 200S", "NEGRO AMARILLO", "CHASISREAL12345", "MOTORREAL", "DUA", "3");
        var e = assertThrows(ResponseStatusException.class, () -> registro.guardar(llegada, 1, b, "admin"));
        assertTrue(e.getReason().contains("inactivo"));
    }); }

    // ---------------------------------------------------------------- Lectura de solicitudes

    @Test void lecturaEsIdempotentePasaAEnAtencionYNoReserva() { caso(id -> {
        var s = servicio.crear(id, false, "", "sixto");
        assertNull(s.vistaEn());
        assertThrows(ResponseStatusException.class, () -> servicio.marcarVista(s.id(), "sixto"));
        var vista = servicio.marcarVista(s.id(), "admin");
        assertEquals("admin", vista.vistaPor()); assertNotNull(vista.vistaEn()); assertEquals("EN_ATENCION", vista.estado());
        assertEquals(vista.vistaEn(), servicio.marcarVista(s.id(), "admin").vistaEn());
        assertEquals(2, servicio.historial(s.id(), "sixto").size());
        assertTrue(disponibilidad.consultar(id).puedeOfrecerse());
    }); }

    // ---------------------------------------------------------------- Registro de ventas

    private RegistroVentasService registroVentas() { return new RegistroVentasService(jdbc, new VentasService(jdbc), permisos()); }

    private RegistroVentasService.Datos datosVenta(String estado, String cliente) {
        return new RegistroVentasService.Datos("EB01-PRUEBA", "", estado, "", "2026-01-01", cliente, new BigDecimal("7000.00"),
            "EFECTIVO", "", "999888777", "SIXTO", "PENDIENTE_RECOJO", "", "PENDIENTE");
    }

    private RegistroVentasService.Entrada entradaVenta(long moto, UUID clave, RegistroVentasService.Datos datos, boolean verificado) {
        long tienda = jdbc.queryForObject("SELECT id_ubicacion FROM ubicacion WHERE codigo='PURUCHUCO_TIENDA'", Long.class);
        return new RegistroVentasService.Entrada(clave, moto, null, tienda, datos, verificado);
    }

    @Test void registroEnProcesoNoVendeYEsIdempotente() { caso(id -> {
        var s = registroVentas(); UUID clave = UUID.randomUUID(); var entrada = entradaVenta(id, clave, datosVenta("EN_PROCESO", "Cliente ficticio"), false);
        var r = s.guardar(null, entrada, "admin");
        assertNull(r.ventaId()); assertEquals("", r.datos().detalle());
        assertEquals(1, s.listar("Cliente ficticio", "2026-01-01", "2026-01-01", 0, "admin").totalElementos());
        assertEquals(1, s.listar("PRUEBA00001234", "", "", 0, "admin").totalElementos());
        assertEquals(r.id(), s.guardar(null, entrada, "admin").id(), "el mismo envío no se guarda dos veces");
        assertTrue(disponibilidad.consultar(id).puedeOfrecerse());
        assertThrows(ResponseStatusException.class, () -> s.listar("", "", "", 0, "sixto"), "Comercial no ve las ventas");
    }); }

    @Test void registroExigeClienteYTelefono() { caso(id -> {
        var s = registroVentas();
        assertThrows(ResponseStatusException.class, () -> s.guardar(null, entradaVenta(id, UUID.randomUUID(), datosVenta("EN_PROCESO", ""), false), "admin"));
        var d = datosVenta("EN_PROCESO", "Cliente ficticio");
        var sinTelefono = new RegistroVentasService.Datos(d.gar(), "", d.estadoComprobante(), "", d.fecha(), d.cliente(), d.precio(),
            d.formaPago(), "", "", d.vendedor(), d.estadoMoto(), "", d.estadoTramite());
        assertThrows(ResponseStatusException.class, () -> s.guardar(null, entradaVenta(id, UUID.randomUUID(), sinTelefono, false), "admin"));
        assertEquals(0, s.listar("", "", "", 0, "admin").totalElementos());
    }); }

    @Test void finalizarExigePagoVerificadoYNoSeAnulaDespues() { caso(id -> {
        var s = registroVentas(); var datos = datosVenta("FINALIZADO", "Cliente ficticio");
        assertThrows(ResponseStatusException.class, () -> s.guardar(null, entradaVenta(id, UUID.randomUUID(), datos, false), "admin"));
        var r = s.guardar(null, entradaVenta(id, UUID.randomUUID(), datos, true), "admin");
        assertNotNull(r.ventaId()); assertEquals("VENDIDA", disponibilidad.consultar(id).estado());
        assertThrows(ResponseStatusException.class, () -> s.guardar(r.id(), entradaVenta(id, UUID.randomUUID(), datosVenta("ANULADO", "Cliente ficticio"), true), "admin"));
    }); }

    @Test void facturacionVendeDesdeAlmacenSinTrasladarNiArmar() { caso(id -> {
        long admin = jdbc.queryForObject("SELECT id_usuario FROM usuario WHERE nombre_usuario='admin'", Long.class);
        long almacen = jdbc.queryForObject("SELECT id_ubicacion FROM ubicacion WHERE codigo='PURUCHUCO_ALM'", Long.class);
        long tienda = jdbc.queryForObject("SELECT id_ubicacion FROM ubicacion WHERE codigo='PURUCHUCO_TIENDA'", Long.class);
        long facturador = jdbc.queryForObject("INSERT INTO usuario(id_rol,nombre_completo,nombre_usuario,clave_hash) SELECT id_rol,'Cristian','cristian','hash' FROM rol WHERE codigo='FACTURACION' RETURNING id_usuario", Long.class);
        new VentasService(jdbc).asignar(facturador, tienda, "admin");
        jdbc.update("INSERT INTO movimiento_motocicleta(id_motocicleta,tipo,id_destino,id_registrador,ocurrido_en) VALUES(?,'UBICACION',?,?,CURRENT_TIMESTAMP + INTERVAL '1 second')", id, almacen, admin);
        jdbc.update("INSERT INTO preparacion_motocicleta_evento(id_motocicleta,estado,motivo,id_actor) VALUES(?,'EN_CAJA','Por ensamblar',?)", id, admin);
        var r = registroVentas().guardar(null, entradaVenta(id, UUID.randomUUID(), datosVenta("FINALIZADO", "Cliente ficticio"), true), "cristian");
        assertNotNull(r.ventaId()); assertEquals("VENDIDA", disponibilidad.consultar(id).estado());
        assertEquals(almacen, jdbc.queryForObject("SELECT id_ubicacion FROM motocicleta_ubicacion_actual WHERE id_motocicleta=?", Long.class, id));
        assertEquals("EN_CAJA", servicio.moto(id, "admin").preparacion());
        assertThrows(ResponseStatusException.class, () -> new VentasService(jdbc).registrar("cristian", null, id, "PAGO-2", "EB01-OTRA", new BigDecimal("7000.00")));
    }); }

    @Test void reporteDeStockSumaOtrasSedesYDetallaPorSede() { caso(id -> {
        long admin = jdbc.queryForObject("SELECT id_usuario FROM usuario WHERE nombre_usuario='admin'", Long.class);
        long taller = jdbc.queryForObject("INSERT INTO ubicacion(codigo,nombre,tipo) VALUES('TALLER_PRUEBA','Taller prueba','TALLER') RETURNING id_ubicacion", Long.class);
        jdbc.update("INSERT INTO movimiento_motocicleta(id_motocicleta,tipo,id_destino,id_registrador,ocurrido_en) VALUES(?,'UBICACION',?,?,CURRENT_TIMESTAMP + INTERVAL '1 second')", id, taller, admin);
        var r = new ReportesService(jdbc).ventas(ReportesService.Periodo.MES);
        var fila = r.stock().stream().filter(x -> x.modelo().equals("CITY")).findFirst().orElseThrow();
        assertEquals(1, fila.otrasSedes());
        assertEquals(fila.total(), fila.enAlmacen() + fila.enTienda() + fila.enCamino() + fila.otrasSedes(), "las columnas suman el total");
        var sede = r.porSede().stream().filter(x -> x.sede().equals("Taller prueba")).findFirst().orElseThrow();
        assertEquals("TALLER", sede.tipo()); assertEquals(1, sede.enSede());
    }); }

    // ---------------------------------------------------------------- Pedidos de ensamblaje

    private EnsamblajeService ensamblaje() {
        jdbc.update("UPDATE mecanico_taller SET id_usuario=(SELECT id_usuario FROM usuario WHERE nombre_usuario='moises') WHERE nombre='MOISES' AND id_usuario IS NULL");
        return new EnsamblajeService(jdbc, servicio, permisos());
    }

    private void avance(EnsamblajeService s, long id, String estado, String actor) {
        var p = s.listar("admin").stream().filter(x -> x.id() == id).findFirst().orElseThrow();
        s.avanzar(id, new EnsamblajeService.Cambio(estado, p.estado(), p.actualizadoEn(), estado.equals("TERMINADO"), ""), actor);
    }

    private void caja(long id) {
        jdbc.update("INSERT INTO preparacion_motocicleta_evento(id_motocicleta,estado,motivo,id_actor) SELECT ?,'EN_CAJA','Unidad de prueba',id_usuario FROM usuario WHERE nombre_usuario='admin'", id);
    }

    @Test void pedidoLlegaAlMecanicoYActualizaLaMismaPreparacion() { caso(id -> {
        jdbc.update("INSERT INTO usuario(id_rol,nombre_completo,nombre_usuario,clave_hash) SELECT id_rol,'Almacén','almacen','hash' FROM rol WHERE codigo='ALMACEN'");
        var s = ensamblaje();
        assertThrows(ResponseStatusException.class, () -> s.crear(new EnsamblajeService.Entrada(id, "MOISES", "", null), "sixto"));
        caja(id);
        assertThrows(ResponseStatusException.class, () -> s.crear(new EnsamblajeService.Entrada(id, "NO EXISTE", "", null), "admin"));
        var p = s.crear(new EnsamblajeService.Entrada(id, "MOISES", "Preparar para exhibición", null), "admin");
        assertEquals(p.id(), s.listar("moises").getFirst().id());
        assertTrue(servicio.moto(id, "admin").armadoPendiente());
        assertThrows(ResponseStatusException.class, () -> s.crear(new EnsamblajeService.Entrada(id, "JAIR", "", null), "admin"), "no se duplica");
        avance(s, p.id(), "EN_PROCESO", "moises"); assertEquals("EN_ENSAMBLAJE", servicio.moto(id, "admin").preparacion());
        avance(s, p.id(), "TERMINADO", "moises"); assertEquals("ARMADA", servicio.moto(id, "admin").preparacion());
        assertFalse(servicio.moto(id, "admin").armadoPendiente());
        assertThrows(ResponseStatusException.class, () -> avance(s, p.id(), "EN_PROCESO", "almacen"), "solo el mecánico asignado");
    }); }

    @Test void elPedidoEsPersonalYLaLecturaNoSignificaArmando() { caso(id -> {
        caja(id); var s = ensamblaje();
        var p = s.crear(new EnsamblajeService.Entrada(id, "MOISES", "Revisar color", null), "admin");
        assertThrows(ResponseStatusException.class, () -> s.listar("sixto"));
        jdbc.update("INSERT INTO usuario(id_rol,nombre_completo,nombre_usuario,clave_hash) SELECT id_rol,'Jair','jair','hash' FROM rol WHERE codigo='ENSAMBLAJE'");
        assertTrue(s.listar("jair").isEmpty());
        assertThrows(ResponseStatusException.class, () -> s.ver(p.id(), "jair"));
        var visto = s.ver(p.id(), "moises");
        assertNotNull(visto.vistoEn()); assertEquals("moises", visto.vistoPor()); assertEquals("PENDIENTE", visto.estado());
    }); }

    @Test void confirmarArmadaExigeConfirmacionYUnaVersionVigente() { caso(id -> {
        caja(id); var s = ensamblaje(); var p = s.crear(new EnsamblajeService.Entrada(id, "MOISES", "", null), "admin");
        var antiguo = new EnsamblajeService.Cambio("EN_PROCESO", p.estado(), p.actualizadoEn(), false, "");
        s.avanzar(p.id(), antiguo, "moises");
        assertThrows(ResponseStatusException.class, () -> s.avanzar(p.id(), antiguo, "moises"), "dos clics no encadenan cambios");
        var actual = s.listar("moises").getFirst();
        assertThrows(ResponseStatusException.class, () -> s.avanzar(p.id(), new EnsamblajeService.Cambio("TERMINADO", actual.estado(), actual.actualizadoEn(), false, ""), "moises"));
        avance(s, p.id(), "TERMINADO", "moises"); var terminado = s.listar("moises").getFirst();
        s.avanzar(p.id(), new EnsamblajeService.Cambio("PENDIENTE", terminado.estado(), terminado.actualizadoEn(), false, "Marqué terminada por error"), "moises");
        assertEquals("EN_ESPERA", servicio.moto(id, "admin").preparacion());
    }); }

    @Test void laReposicionSeEnviaAAlmacenAntesDePrepararse() { caso(id -> {
        long destino = jdbc.queryForObject("SELECT id_ubicacion FROM ubicacion WHERE codigo='PURUCHUCO_TIENDA'", Long.class);
        long rep = jdbc.queryForObject("INSERT INTO solicitud_ensamblaje(id_solicitante,id_destino) SELECT id_usuario,? FROM usuario WHERE nombre_usuario='sixto' RETURNING id_solicitud", Long.class, destino);
        jdbc.update("INSERT INTO solicitud_ensamblaje_detalle(id_solicitud,marca,modelo,color,cantidad) VALUES(?,'RONCO','CITY','GRIS',1)", rep);
        jdbc.update("INSERT INTO solicitud_ensamblaje_evento(id_solicitud,estado,id_registrador) SELECT ?,'PENDIENTE',id_usuario FROM usuario WHERE nombre_usuario='sixto'", rep);
        assertThrows(ResponseStatusException.class, () -> ensamblaje().enviar(rep, "sixto"));
        assertNull(ensamblaje().envios("admin").getFirst().enviadaEn());
        caja(id); ensamblaje().crear(new EnsamblajeService.Entrada(id, "MOISES", "", rep), "admin");
        assertNotNull(ensamblaje().envios("admin").getFirst().enviadaEn());
        assertEquals(rep, ensamblaje().envios("sixto").getFirst().id());
        assertTrue(ensamblaje().envios("otro").isEmpty());
    }); }
}
