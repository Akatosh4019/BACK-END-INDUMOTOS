package pe.indumotos.reportes.application.service;

import java.util.Locale;
import org.springframework.stereotype.Service;
import pe.indumotos.reportes.application.port.in.ReportesUseCase;
import pe.indumotos.reportes.application.port.out.ReportesRepository;
import pe.indumotos.shared.domain.ReglaNegocioException;

/** Reportes de solo lectura sobre ventas registradas por Facturación y el stock actual. */
@Service
public class ReportesService implements ReportesUseCase {
    private final ReportesRepository reportes;

    public ReportesService(ReportesRepository reportes) { this.reportes = reportes; }

    public static Periodo periodo(String valor) {
        try { return Periodo.valueOf((valor == null ? "MES" : valor.trim()).toUpperCase(Locale.ROOT)); }
        catch (IllegalArgumentException ex) {
            throw ReglaNegocioException.invalido("Periodo no válido: usa SEMANA, MES o ANIO");
        }
    }

    @Override
    public ReporteVentas ventas(String periodo) {
        return ventas(periodo(periodo));
    }

    @Override
    public ReporteVentas ventas(Periodo p) {
        return reportes.ventas(p);
    }
}
