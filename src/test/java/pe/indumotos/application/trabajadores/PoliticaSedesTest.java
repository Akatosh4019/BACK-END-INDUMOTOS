package pe.indumotos.application.trabajadores;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.List;
import org.junit.jupiter.api.Test;

class PoliticaSedesTest {
    @Test
    void cadaTrabajadorTieneUnaSolaSede() {
        assertNull(PoliticaSedes.validar("COMERCIAL", List.of("TIENDA")));
        assertEquals("Cada trabajador trabaja en una sola sede", PoliticaSedes.validar("COMERCIAL", List.of("TIENDA", "TIENDA")));
        assertEquals("Cada trabajador trabaja en una sola sede", PoliticaSedes.validar("ALMACEN", List.of("ALMACEN", "DESPACHO")));
        assertEquals("Cada trabajador trabaja en una sola sede", PoliticaSedes.validar("ADMIN", List.of("TIENDA", "ALMACEN")));
    }

    @Test
    void losRolesDeTiendaSoloTrabajanEnTiendas() {
        for (String rol : List.of("VITRINA", "COMERCIAL", "FACTURACION")) {
            assertEquals("Elige la tienda donde trabajará", PoliticaSedes.validar(rol, List.of()));
            assertEquals("Este rol solo puede trabajar en una tienda", PoliticaSedes.validar(rol, List.of("ALMACEN")));
        }
        assertEquals(List.of("COMERCIAL", "FACTURACION", "VITRINA"), PoliticaSedes.rolesConTienda());
        assertTrue(PoliticaSedes.requiereTienda("VITRINA"));
        assertFalse(PoliticaSedes.requiereTienda("ALMACEN"));
    }

    @Test
    void almacenYEnsamblajeTienenSusTiposDeSede() {
        assertNull(PoliticaSedes.validar("ALMACEN", List.of("DESPACHO")));
        assertEquals("Este rol trabaja en: almacén, despacho", PoliticaSedes.validar("ALMACEN", List.of("TIENDA")));
        assertNull(PoliticaSedes.validar("ENSAMBLAJE", List.of("TALLER")));
        assertEquals("Este rol trabaja en: almacén, tienda, taller", PoliticaSedes.validar("ENSAMBLAJE", List.of("DESPACHO")));
        assertEquals(List.of("ALMACEN", "DESPACHO"), PoliticaSedes.tipos("ALMACEN"));
    }

    @Test
    void administracionEInventariosVenTodoSinSede() {
        for (String rol : List.of("ADMIN", "INVENTARIOS")) {
            assertNull(PoliticaSedes.validar(rol, List.of()));
            assertTrue(PoliticaSedes.alcanceGlobal(rol));
        }
        assertFalse(PoliticaSedes.alcanceGlobal("FACTURACION"));
    }

    @Test
    void losRolesNuevosNecesitanUnaSedeDeCualquierTipo() {
        assertEquals("Elige la sede donde trabaja", PoliticaSedes.validar("SUPERVISOR", List.of()));
        assertNull(PoliticaSedes.validar("SUPERVISOR", List.of("TALLER")));
        assertFalse(PoliticaSedes.alcanceGlobal("SUPERVISOR"));
    }
}
