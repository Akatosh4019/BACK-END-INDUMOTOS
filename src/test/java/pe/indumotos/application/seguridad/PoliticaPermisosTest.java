package pe.indumotos.application.seguridad;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PoliticaPermisosTest {
    private static final List<String> TODOS = List.of("CATALOGO_VER", "INVENTARIO_CONSULTAR", "VENTAS_REGISTRAR", "USUARIOS_CREAR");

    @Test
    void vitrinaSoloPuedeTenerVerCatalogo() {
        assertNull(PoliticaPermisos.validar("VITRINA", Set.of("CATALOGO_VER"), TODOS));
        assertNotNull(PoliticaPermisos.validar("VITRINA", Set.of("CATALOGO_VER", "INVENTARIO_CONSULTAR"), TODOS));
        assertNotNull(PoliticaPermisos.validar("VITRINA", Set.of(), TODOS));
        assertEquals("No disponible para la pantalla de mostrador", PoliticaPermisos.motivoBloqueo("VITRINA", "INVENTARIO_CONSULTAR"));
        assertNull(PoliticaPermisos.motivoBloqueo("VITRINA", "CATALOGO_VER"));
        assertNotNull(PoliticaPermisos.motivoRolFijo("VITRINA"));
    }

    @Test
    void administracionConservaTodo() {
        assertNull(PoliticaPermisos.validar("ADMIN", Set.copyOf(TODOS), TODOS));
        assertNotNull(PoliticaPermisos.validar("ADMIN", Set.of("CATALOGO_VER"), TODOS));
        assertNull(PoliticaPermisos.motivoBloqueo("ADMIN", "USUARIOS_CREAR"));
    }

    @Test
    void losDemasRolesCombinanCatalogoConOtrosPermisosPeroNoReservados() {
        assertNull(PoliticaPermisos.validar("COMERCIAL", Set.of("CATALOGO_VER", "INVENTARIO_CONSULTAR"), TODOS));
        assertNull(PoliticaPermisos.motivoRolFijo("COMERCIAL"));
        assertNotNull(PoliticaPermisos.validar("COMERCIAL", Set.of("USUARIOS_CREAR"), TODOS));
        assertNotNull(PoliticaPermisos.validar("COMERCIAL", Set.of("VENTAS_REGISTRAR"), TODOS));
        assertNull(PoliticaPermisos.validar("FACTURACION", Set.of("VENTAS_REGISTRAR"), TODOS));
        assertNull(PoliticaPermisos.validar("SUPERVISOR", Set.of("CATALOGO_VER", "INVENTARIO_CONSULTAR"), TODOS));
    }
}
