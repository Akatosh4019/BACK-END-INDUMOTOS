package pe.indumotos.reportes.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Test;
import pe.indumotos.shared.domain.ReglaNegocioException;

class ReportesServiceTest {
    @Test
    void aceptaLosTresPeriodosSinImportarMayusculasYUsaMesPorDefecto() {
        assertEquals(ReportesService.Periodo.SEMANA, ReportesService.periodo("semana"));
        assertEquals(ReportesService.Periodo.ANIO, ReportesService.periodo(" ANIO "));
        assertEquals(ReportesService.Periodo.MES, ReportesService.periodo(null));
    }

    @Test
    void rechazaUnPeriodoDesconocido() {
        assertThrows(ReglaNegocioException.class, () -> ReportesService.periodo("SIEMPRE"));
        assertThrows(ReglaNegocioException.class, () -> ReportesService.periodo("1 day; DROP TABLE venta_motocicleta"));
    }
}
