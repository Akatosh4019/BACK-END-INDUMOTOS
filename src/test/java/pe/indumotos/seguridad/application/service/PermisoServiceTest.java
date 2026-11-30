package pe.indumotos.seguridad.application.service;

import static org.junit.jupiter.api.Assertions.*;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import pe.indumotos.seguridad.application.port.out.PermisoRepository;

class PermisoServiceTest {
    private final Memoria repository = new Memoria();
    private final PermisoService service = new PermisoService(repository);

    @Test
    void rolVigenteYExcepcionesSeAplicanEnCadaConsulta() {
        assertTrue(service.permitido("miguel", "FICHAS_REGISTRAR"));
        assertFalse(service.permitido("miguel", "LLEGADAS_REGISTRAR"));

        service.guardarExcepcion(2, "LLEGADAS_REGISTRAR", "PERMITIR");
        assertTrue(service.permitido("miguel", "LLEGADAS_REGISTRAR"));

        service.guardarExcepcion(2, "FICHAS_REGISTRAR", "DENEGAR");
        assertFalse(service.permitido("miguel", "FICHAS_REGISTRAR"));

        service.cambiarRol(2, "ALMACEN");
        assertFalse(service.permitido("miguel", "FICHAS_REGISTRAR"));
        assertTrue(service.permitido("miguel", "LLEGADAS_REGISTRAR"));

        service.retirarExcepcion(2, "FICHAS_REGISTRAR");
        assertFalse(service.permitido("miguel", "FICHAS_REGISTRAR"));
        service.retirarExcepcion(2, "LLEGADAS_REGISTRAR");
        assertTrue(service.permitido("miguel", "LLEGADAS_REGISTRAR"));
    }

    @Test
    void administradorNoPierdePermisosYCuentaInactivaNuncaTieneAcceso() {
        repository.omitirAsignacionAdmin = true;
        assertTrue(service.permitido("admin", "USUARIOS_CREAR"));
        assertTrue(service.permitido("admin", "PERMISOS_ASIGNAR"));
        assertTrue(service.consultarPropios("admin").permisos().stream()
            .anyMatch(p -> p.codigo().equals("PERMISOS_ASIGNAR") && p.permitido()));
        assertFalse(service.permitido("admin", "PERMISO_INEXISTENTE"));
        assertThrows(ResponseStatusException.class,
            () -> service.guardarExcepcion(1, "USUARIOS_CREAR", "DENEGAR"));
        assertTrue(service.permitido("admin", "USUARIOS_CREAR"));
        repository.activo = false;
        assertFalse(service.permitido("miguel", "FICHAS_REGISTRAR"));
    }

    @Test
    void soloAdministracionPuedeGestionarCatalogoAunqueSeIntenteAsignarExcepcion() {
        assertTrue(service.permitido("admin", "CATALOGO_GESTIONAR"));
        assertFalse(service.permitido("miguel", "CATALOGO_GESTIONAR"));
        assertThrows(ResponseStatusException.class,
            () -> service.guardarExcepcion(2, "CATALOGO_GESTIONAR", "PERMITIR"));
    }

    @Test
    void privilegiosAdministrativosNoSeConcedenAUnRolOperativo() {
        assertThrows(ResponseStatusException.class,
            () -> service.guardarExcepcion(2, "USUARIOS_CREAR", "PERMITIR"));
        assertThrows(ResponseStatusException.class,
            () -> service.guardarExcepcion(2, "PERMISOS_ASIGNAR", "PERMITIR"));
        assertThrows(ResponseStatusException.class,
            () -> service.cambiarRol(2, "INEXISTENTE"));
    }

    @Test
    void laCuentaVitrinaNoRecibeOtrosPermisosNiPorExcepcion() {
        assertTrue(service.permitido("vitrina", "CATALOGO_VER"));
        assertThrows(ResponseStatusException.class,
            () -> service.guardarExcepcion(3, "INVENTARIO_CONSULTAR", "PERMITIR"));
        assertFalse(service.permitido("vitrina", "INVENTARIO_CONSULTAR"));
        // Aunque llegara un dato viejo con la excepción guardada, no se concede.
        repository.guardarExcepcion(3, "INVENTARIO_CONSULTAR", "PERMITIR");
        assertFalse(service.permitido("vitrina", "INVENTARIO_CONSULTAR"));
    }

    @Test
    void reportesSoloParaAdministracionTambienPorExcepcion() {
        assertTrue(service.permitido("admin", "REPORTES_CONSULTAR"));
        assertThrows(ResponseStatusException.class,
            () -> service.guardarExcepcion(2, "REPORTES_CONSULTAR", "PERMITIR"));
        assertFalse(service.permitido("miguel", "REPORTES_CONSULTAR"));
    }

    @Test
    void noSeCambiaElRolSiLasSedesNoCumplenLasReglasDelNuevo() {
        // miguel trabaja en un almacén: no puede pasar a Vitrina ni a Comercial (solo tiendas).
        var error = assertThrows(ResponseStatusException.class, () -> service.cambiarRol(2, "VITRINA"));
        assertTrue(error.getReason().contains("solo puede trabajar en una tienda"));
        assertThrows(ResponseStatusException.class, () -> service.cambiarRol(2, "COMERCIAL"));
        assertEquals("INVENTARIOS", service.consultar(2).rolCodigo());
        service.cambiarRol(2, "ALMACEN");
        assertEquals("ALMACEN", service.consultar(2).rolCodigo());
    }

    @Test
    void laSesionDeVitrinaEsDePantalla() {
        assertEquals("PANTALLA", service.consultarPropios("vitrina").modo());
        assertEquals("TRABAJADOR", service.consultarPropios("miguel").modo());
        assertEquals("TRABAJADOR", service.consultarPropios("admin").modo());
    }

    @Test
    void avisaCuandoLaSedeNoCumpleLaReglaDelRol() {
        // Vitrina (id 3) tiene su tienda; Administración no necesita sede.
        assertNull(service.consultar(3).avisoSede());
        assertNull(service.consultar(1).avisoSede());
        repository.sedes.put(3L, List.of("TIENDA", "TIENDA"));
        assertEquals("Cada trabajador trabaja en una sola sede", service.consultar(3).avisoSede());
        repository.sedes.remove(3L);
        assertEquals("Elige la tienda donde trabajará", service.consultar(3).avisoSede());
    }

    private static class Memoria implements PermisoRepository {
        private final Map<Long, String> roles = new HashMap<>(Map.of(1L, "ADMIN", 2L, "INVENTARIOS", 3L, "VITRINA"));
        private final Map<String, String> excepciones = new HashMap<>();
        private boolean activo = true;
        private boolean omitirAsignacionAdmin;
        private final List<String> codigos = List.of("USUARIOS_CREAR", "PERMISOS_ASIGNAR",
            "LLEGADAS_REGISTRAR", "FICHAS_REGISTRAR", "INVENTARIO_CONSULTAR", "CATALOGO_GESTIONAR",
            "CATALOGO_VER", "REPORTES_CONSULTAR");

        @Override public Cuenta buscarPorNombre(String nombre) {
            return switch (nombre) {
                case "admin" -> buscarPorId(1);
                case "miguel" -> buscarPorId(2);
                case "vitrina" -> buscarPorId(3);
                default -> null;
            };
        }
        @Override public Cuenta buscarPorId(long id) {
            if (!roles.containsKey(id)) return null;
            return new Cuenta(id, id == 1 ? "admin" : id == 2 ? "miguel" : "vitrina", roles.get(id),
                activo ? "ACTIVO" : "INACTIVO", "ACTIVO");
        }
        @Override public boolean existeRolActivo(String codigo) {
            return List.of("ADMIN", "ALMACEN", "INVENTARIOS", "VITRINA", "COMERCIAL").contains(codigo);
        }
        @Override public boolean existePermiso(String codigo) { return codigos.contains(codigo); }
        @Override public List<Asignacion> asignaciones(long usuarioId) {
            return codigos.stream().map(c -> new Asignacion(c,
                switch (roles.get(usuarioId)) {
                    case "ADMIN" -> !omitirAsignacionAdmin && List.of("USUARIOS_CREAR", "PERMISOS_ASIGNAR", "INVENTARIO_CONSULTAR", "CATALOGO_GESTIONAR").contains(c);
                    case "ALMACEN" -> List.of("LLEGADAS_REGISTRAR", "INVENTARIO_CONSULTAR").contains(c);
                    case "VITRINA" -> "CATALOGO_VER".equals(c);
                    default -> List.of("FICHAS_REGISTRAR", "INVENTARIO_CONSULTAR").contains(c);
                }, excepciones.get(usuarioId + ":" + c))).toList();
        }
        @Override public void cambiarRol(long id, String codigo) { roles.put(id, codigo); }
        private final Map<Long, List<String>> sedes = new HashMap<>(Map.of(2L, List.of("ALMACEN"), 3L, List.of("TIENDA")));
        @Override public List<String> tiposSede(long id) { return sedes.getOrDefault(id, List.of()); }
        @Override public void guardarExcepcion(long id, String codigo, String decision) {
            excepciones.put(id + ":" + codigo, decision);
        }
        @Override public void retirarExcepcion(long id, String codigo) {
            excepciones.remove(id + ":" + codigo);
        }
    }
}
