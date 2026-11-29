package pe.indumotos.application.trabajadores;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.List;
import org.junit.jupiter.api.Test;

class PoliticaSedesTest {
    @Test
    void vitrinaTieneExactamenteUnaTienda() {
        assertNull(PoliticaSedes.validar("VITRINA", List.of("TIENDA")));
        assertEquals("Elige la tienda donde trabajará", PoliticaSedes.validar("VITRINA", List.of()));
        assertEquals("Una cuenta de Vitrina pertenece a una sola tienda", PoliticaSedes.validar("VITRINA", List.of("TIENDA", "TIENDA")));
        assertEquals("Este rol solo puede trabajar en tiendas", PoliticaSedes.validar("VITRINA", List.of("ALMACEN")));
    }

    @Test
    void comercialYFacturacionUsanUnaOVariasTiendas() {
        assertNull(PoliticaSedes.validar("COMERCIAL", List.of("TIENDA", "TIENDA")));
        assertEquals("Este rol solo puede trabajar en tiendas", PoliticaSedes.validar("FACTURACION", List.of("TIENDA", "ALMACEN")));
    }

    @Test
    void administracionNoNecesitaSedeYLosDemasAlMenosUna() {
        assertNull(PoliticaSedes.validar("ADMIN", List.of()));
        assertNull(PoliticaSedes.validar("ALMACEN", List.of("ALMACEN", "TALLER")));
        assertEquals("Elige al menos una sede donde trabaja", PoliticaSedes.validar("SUPERVISOR", List.of()));
    }

    @Test
    void unaSolaListaDeRolesQueTrabajanPorTienda() {
        assertEquals(List.of("COMERCIAL", "FACTURACION", "VITRINA"), PoliticaSedes.rolesConTienda());
        assertTrue(PoliticaSedes.requiereTienda("VITRINA"));
        assertFalse(PoliticaSedes.requiereTienda("ALMACEN"));
        assertFalse(PoliticaSedes.requiereTienda("ADMIN"));
    }
}
