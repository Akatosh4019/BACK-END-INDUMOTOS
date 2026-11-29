package pe.indumotos.presentation.trabajadores;

import static org.junit.jupiter.api.Assertions.assertFalse;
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
}
