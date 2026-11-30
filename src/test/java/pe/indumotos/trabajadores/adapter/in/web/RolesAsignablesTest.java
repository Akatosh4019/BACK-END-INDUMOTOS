package pe.indumotos.trabajadores.adapter.in.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

class RolesAsignablesTest {
    @Test
    void comercialFacturacionYVitrinaRequierenTienda() {
        assertTrue(pe.indumotos.trabajadores.domain.ReglasTrabajador.requiereTienda("COMERCIAL"));
        assertTrue(pe.indumotos.trabajadores.domain.ReglasTrabajador.requiereTienda("FACTURACION"));
        assertTrue(pe.indumotos.trabajadores.domain.ReglasTrabajador.requiereTienda("VITRINA"));
    }

    @Test
    void losDemasRolesYLosPersonalizadosNoLlevanTienda() {
        assertFalse(pe.indumotos.trabajadores.domain.ReglasTrabajador.requiereTienda("ALMACEN"));
        assertFalse(pe.indumotos.trabajadores.domain.ReglasTrabajador.requiereTienda("ADMIN"));
        assertFalse(pe.indumotos.trabajadores.domain.ReglasTrabajador.requiereTienda("SUPERVISOR"));
        assertFalse(pe.indumotos.trabajadores.domain.ReglasTrabajador.requiereTienda(null));
    }

    @Test
    void marcaParaRevisarLasCuentasQueNoCumplenLaRegla() {
        assertNull(pe.indumotos.trabajadores.domain.ReglasTrabajador.revisarSedes("COMERCIAL", "TIENDA"));
        assertNull(pe.indumotos.trabajadores.domain.ReglasTrabajador.revisarSedes("ADMIN", null));
        assertEquals("Cada trabajador trabaja en una sola sede", pe.indumotos.trabajadores.domain.ReglasTrabajador.revisarSedes("COMERCIAL", "TIENDA,TIENDA"));
        assertEquals("Elige la sede donde trabaja", pe.indumotos.trabajadores.domain.ReglasTrabajador.revisarSedes("ALMACEN", ""));
        assertEquals("Este rol trabaja en: almacén, despacho", pe.indumotos.trabajadores.domain.ReglasTrabajador.revisarSedes("ALMACEN", "TIENDA"));
    }
}
