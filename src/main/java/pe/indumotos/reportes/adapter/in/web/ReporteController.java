package pe.indumotos.reportes.adapter.in.web;

import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import pe.indumotos.reportes.application.service.RotacionService;
import pe.indumotos.reportes.application.service.ReportesService;

/** Análisis → Reportes. Solo lectura; requiere REPORTES_CONSULTAR (reservado para Administración). */
@RestController
@RequestMapping("/api/v1/reportes")
public class ReporteController {
    private final ReportesService reportes;
    private final RotacionService rotacion;

    public ReporteController(ReportesService reportes, RotacionService rotacion) {
        this.reportes = reportes; this.rotacion = rotacion;
    }

    /**
     * Rotación de cada modelo (alta, media, baja o sin ventas), stock y mínimo sugerido. Ventana: 30, 60, 90 o 180 días.
     * Sin {@code tiendaId} es de toda la empresa y avisa en qué tiendas falta cada modelo de alta rotación.
     */
    @GetMapping("/rotacion")
    public RotacionService.ReporteRotacion rotacion(@RequestParam(required = false) Integer dias,
                                                    @RequestParam(required = false) Long tiendaId) {
        return rotacion.reporte(RotacionService.ventana(dias), tiendaId);
    }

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
