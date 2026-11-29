package pe.indumotos.presentation.reportes;

import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import pe.indumotos.application.ventas.ReportesService;

/** Análisis → Reportes. Solo lectura; requiere REPORTES_CONSULTAR (reservado para Administración). */
@RestController
@RequestMapping("/api/v1/reportes")
public class ReporteController {
    private final ReportesService reportes;

    public ReporteController(ReportesService reportes) { this.reportes = reportes; }

    /** Ventas del periodo (SEMANA, MES o ANIO) y stock actual por modelo. */
    @GetMapping("/ventas")
    public ReportesService.ReporteVentas ventas(@RequestParam(defaultValue = "MES") String periodo) {
        return reportes.ventas(ReportesService.periodo(periodo));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> error(ResponseStatusException ex) {
        return ResponseEntity.status(ex.getStatusCode()).body(Map.of("error",
            ex.getReason() == null ? "No se pudo generar el reporte" : ex.getReason()));
    }
}
