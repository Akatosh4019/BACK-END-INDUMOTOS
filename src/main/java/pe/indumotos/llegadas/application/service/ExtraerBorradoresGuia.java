package pe.indumotos.llegadas.application.service;

import pe.indumotos.llegadas.application.port.in.ExtraerBorradoresGuiaUseCase;
import pe.indumotos.llegadas.application.port.in.RegistrarLlegadaUseCase;
import pe.indumotos.llegadas.application.port.out.LecturasGuiaRepository;
import pe.indumotos.llegadas.application.port.out.LectorTextoGuia;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.indumotos.llegadas.application.port.out.GuiaLlegadaRepository;
import pe.indumotos.shared.domain.ReglaNegocioException;

@Service
public class ExtraerBorradoresGuia implements ExtraerBorradoresGuiaUseCase {
    private static final Pattern CHASIS = Pattern.compile(
            "(?i)Chasis[^A-Z0-9\\r\\n]{0,4}([A-Z0-9]{12,24})");
    private static final Pattern MOTOR = Pattern.compile(
            "(?i)Motor[^A-Z0-9\\r\\n]{0,4}([A-Z0-9]{8,30})");
    private static final Pattern MARCA = Pattern.compile(
            "(?i)Marca[^A-Z0-9\\r\\n]{0,4}([A-Z][A-Z0-9 ]{1,25}?)(?=\\s*Chasis|\\r?\\n|$)");
    private static final Pattern MODELO = Pattern.compile(
            "(?i)Modelo[^A-Z0-9\\r\\n]{0,4}([A-Z][A-Z0-9 .]{1,25}?)" +
            "(?=\\s*Color|\\s*Marca|\\r?\\n|$)");
    private static final Pattern COLOR = Pattern.compile(
            "(?i)Color[^A-Z0-9\\r\\n]{0,4}([A-Z][A-Z, /]{1,25}?)" +
            "(?=\\s*Marca|\\s*Chasis|\\r?\\n|$)");
    private static final Pattern DUA = Pattern.compile(
            "\\b(\\d{3}-\\d{4}-\\d{2}-\\d{5,6}[-:]\\d{2})");
    private static final Pattern ITEM = Pattern.compile("(?i)(?:IT|1T)[ .:_-]*(\\d{1,4})");

    private final RegistrarLlegadaUseCase llegadas;
    private final GuiaLlegadaRepository imagenes;
    private final LecturasGuiaRepository lecturas;
    private final LectorTextoGuia lector;

    public ExtraerBorradoresGuia(RegistrarLlegadaUseCase llegadas, GuiaLlegadaRepository imagenes,
            LecturasGuiaRepository lecturas, LectorTextoGuia lector) {
        this.llegadas = llegadas;
        this.imagenes = imagenes;
        this.lecturas = lecturas;
        this.lector = lector;
    }

    @Override
    @Transactional
    public Resultado extraer(long llegadaId) {
        llegadas.consultar(llegadaId);
        var guardadas = lecturas.fotosAnalizadas(llegadaId);
        if (guardadas.isPresent())
            return new Resultado(guardadas.get(), lecturas.sugerencias(llegadaId));
        var fotos = imagenes.listar(llegadaId);
        if (fotos.isEmpty())
            throw ReglaNegocioException.invalido("Esta guía no tiene fotos para autocompletar.");
        List<Sugerencia> sugerencias = new ArrayList<>();
        Set<String> chasisVistos = new HashSet<>();
        for (var foto : fotos) {
            var imagen = imagenes.buscar(llegadaId, foto.id());
            String texto = lector.leer(imagen.tipoMime(), imagen.contenido());
            for (Sugerencia sugerencia : analizar(texto, foto.orden())) {
                if (chasisVistos.add(sugerencia.chasisCompleto())) sugerencias.add(sugerencia);
            }
        }
        lecturas.guardar(llegadaId, fotos.size(), sugerencias);
        return new Resultado(fotos.size(), sugerencias);
    }

    List<Sugerencia> analizar(String texto, int pagina) {
        List<Sugerencia> resultado = new ArrayList<>();
        Matcher chasis = CHASIS.matcher(texto);
        while (chasis.find()) {
            int inicio = Math.max(0, chasis.start() - 220);
            int fin = Math.min(texto.length(), chasis.end() + 180);
            String antes = texto.substring(inicio, chasis.start());
            String despues = texto.substring(chasis.end(), fin);
            resultado.add(new Sugerencia(
                    pagina,
                    ultimo(MARCA, antes),
                    ultimo(MODELO, antes),
                    ultimo(COLOR, antes),
                    chasis.group(1).toUpperCase(),
                    primero(MOTOR, despues),
                    primero(DUA, despues),
                    primero(ITEM, despues)));
        }
        return resultado;
    }

    private String ultimo(Pattern patron, String texto) {
        Matcher matcher = patron.matcher(texto);
        String valor = "";
        while (matcher.find()) valor = matcher.group(1).trim();
        return valor;
    }

    private String primero(Pattern patron, String texto) {
        Matcher matcher = patron.matcher(texto);
        return matcher.find() ? matcher.group(1).trim() : "";
    }
}
