package pe.indumotos.trabajadores.adapter.in.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

class RolesAsignablesTest {
    @Test
    void comercialFacturacionYVitrinaRequierenTienda() {
        assertTrue(UsuarioController.requiereTienda("COMERCIAL"));
        assertTrue(UsuarioController.requiereTienda("FACTURACION"));
        assertTrue(UsuarioController.requiereTienda("VITRINA"));
    }

    @Test
    void losDemasRolesYLosPersonalizadosNoLlevanTienda() {
        assertFalse(UsuarioController.requiereTienda("ALMACEN"));
        assertFalse(UsuarioController.requiereTienda("ADMIN"));
        assertFalse(UsuarioController.requiereTienda("SUPERVISOR"));
        assertFalse(UsuarioController.requiereTienda(null));
    }

    @Test
    void marcaParaRevisarLasCuentasQueNoCumplenLaRegla() {
        assertNull(UsuarioController.revisarSedes("COMERCIAL", "TIENDA"));
        assertNull(UsuarioController.revisarSedes("ADMIN", null));
        assertEquals("Cada trabajador trabaja en una sola sede", UsuarioController.revisarSedes("COMERCIAL", "TIENDA,TIENDA"));
        assertEquals("Elige la sede donde trabaja", UsuarioController.revisarSedes("ALMACEN", ""));
        assertEquals("Este rol trabaja en: almacén, despacho", UsuarioController.revisarSedes("ALMACEN", "TIENDA"));
    }
}
