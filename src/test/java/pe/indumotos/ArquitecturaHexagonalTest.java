package pe.indumotos;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Reglas de la arquitectura hexagonal, comprobadas sobre el código fuente de TODOS los módulos.
 * Si una prueba falla, el mensaje indica el archivo y el import que rompe la regla.
 *
 * <pre>
 * pe.indumotos.&lt;modulo&gt;
 *   domain                 reglas y modelos puros (sin Spring, sin adaptadores)
 *   application.port.in    casos de uso que ofrece el módulo (interfaces)
 *   application.port.out   lo que el módulo necesita de afuera (BD, servicios externos)
 *   application.service    implementación de los casos de uso
 *   adapter.in.*           controladores REST y tareas programadas
 *   adapter.out.*          JDBC, OCR, consulta DNI, otros módulos
 * </pre>
 */
class ArquitecturaHexagonalTest {
    private static final Path RAIZ = Path.of("src/main/java/pe/indumotos");
    private static final Pattern IMPORT = Pattern.compile("^import\\s+(?:static\\s+)?([\\w.]+)", Pattern.MULTILINE);
    /** Acceso a datos: solo los adaptadores de salida hablan con la base de datos. */
    private static final Predicate<String> PERSISTENCIA = i -> i.startsWith("org.springframework.jdbc")
        || i.startsWith("org.springframework.dao") || i.startsWith("java.sql") || i.startsWith("javax.sql");
    private static final Predicate<String> WEB = i -> i.startsWith("org.springframework.web")
        || i.startsWith("org.springframework.http") || i.startsWith("jakarta.servlet");

    private record Fuente(Path ruta, String modulo, String capa, String texto, List<String> imports) {}

    private static List<Fuente> fuentes() throws IOException {
        try (Stream<Path> archivos = Files.walk(RAIZ)) {
            var lista = new ArrayList<Fuente>();
            for (Path ruta : archivos.filter(p -> p.toString().endsWith(".java")).toList()) {
                Path relativa = RAIZ.relativize(ruta);
                if (relativa.getNameCount() < 3) continue;
                String capa = relativa.subpath(1, relativa.getNameCount() - 1).toString().replace('\\', '/').replace('/', '.');
                String texto = Files.readString(ruta);
                var imports = new ArrayList<String>();
                var m = IMPORT.matcher(texto);
                while (m.find()) imports.add(m.group(1));
                lista.add(new Fuente(relativa, relativa.getName(0).toString(), capa, texto, imports));
            }
            assertFalse(lista.isEmpty(), "No se encontró el código fuente en " + RAIZ.toAbsolutePath());
            return lista;
        }
    }

    private static void verificar(String regla, Predicate<Fuente> aplica, Predicate<String> prohibido) throws IOException {
        var faltas = new ArrayList<String>();
        for (Fuente f : fuentes()) {
            if (!aplica.test(f)) continue;
            for (String i : f.imports()) if (prohibido.test(i)) faltas.add(f.ruta() + " -> " + i);
        }
        assertTrue(faltas.isEmpty(), regla + ":\n  " + String.join("\n  ", faltas));
    }

    private static boolean esCapa(String paquete, String capa) {
        return paquete.matches("pe\\.indumotos\\.\\w+\\." + Pattern.quote(capa) + "(\\..*)?");
    }

    @Test
    void elDominioEsJavaPuro() throws IOException {
        verificar("El dominio no depende de Spring ni de otras capas", f -> f.capa().startsWith("domain"),
            i -> i.startsWith("org.springframework") || esCapa(i, "application") || esCapa(i, "adapter"));
    }

    @Test
    void laAplicacionNoConoceLosAdaptadores() throws IOException {
        verificar("application no importa adapter", f -> f.capa().startsWith("application"), i -> esCapa(i, "adapter"));
    }

    @Test
    void laAplicacionNoConoceSqlNiHttp() throws IOException {
        verificar("application no usa JDBC, excepciones de BD ni HTTP", f -> f.capa().startsWith("application"),
            PERSISTENCIA.or(WEB));
    }

    @Test
    void losCasosDeUsoSeUsanPorSuPuertoDeEntrada() throws IOException {
        verificar("nadie importa un servicio concreto: se usa su interfaz de application.port.in",
            f -> true, i -> esCapa(i, "application.service"));
    }

    @Test
    void cadaServicioImplementaUnPuertoDeEntrada() throws IOException {
        var sinPuerto = fuentes().stream()
            .filter(f -> f.capa().equals("application.service"))
            .filter(f -> !Pattern.compile("class \\w+ implements [\\w, ]*UseCase").matcher(f.texto()).find())
            .map(Fuente::ruta).map(Path::toString).toList();
        assertTrue(sinPuerto.isEmpty(), "Servicios sin interfaz en application.port.in:\n  " + String.join("\n  ", sinPuerto));
    }

    @Test
    void losControladoresSoloUsanPuertosDeEntrada() throws IOException {
        verificar("adapter.in no importa application.port.out ni adapter.out", f -> f.capa().startsWith("adapter.in"),
            i -> esCapa(i, "application.port.out") || esCapa(i, "adapter.out"));
    }

    @Test
    void soloLosAdaptadoresDeSalidaUsanLaBaseDeDatos() throws IOException {
        verificar("solo adapter.out usa JDBC", f -> !f.capa().startsWith("adapter.out"), PERSISTENCIA);
    }

    @Test
    void losAdaptadoresNoImplementanCasosDeUso() throws IOException {
        // Un adaptador de salida que implementa un caso de uso mezcla reglas con SQL: va en application.service.
        var mezclados = fuentes().stream()
            .filter(f -> f.capa().startsWith("adapter"))
            .filter(f -> Pattern.compile("implements [\\w, .]*UseCase\\b").matcher(f.texto()).find())
            .map(Fuente::ruta).map(Path::toString).toList();
        assertTrue(mezclados.isEmpty(), "Adaptadores que implementan un caso de uso:\n  " + String.join("\n  ", mezclados));
    }

    @Test
    void losErroresHttpSoloSeDecidenEnLaEntrada() throws IOException {
        // Las reglas lanzan ReglaNegocioException; traducirla a HTTP es tarea de adapter.in.
        verificar("ResponseStatusException solo en adapter.in", f -> !f.capa().startsWith("adapter.in"),
            i -> i.equals("org.springframework.web.server.ResponseStatusException"));
    }

    @Test
    void cadaArchivoVaEnUnaCapaConocida() throws IOException {
        var desconocidos = fuentes().stream()
            .filter(f -> !f.capa().matches("domain|application\\.(service|port\\.(in|out))|adapter\\.(in|out)(\\.\\w+)+"
                + "|security"))
            .map(f -> f.ruta() + " (" + f.capa() + ")").toList();
        assertTrue(desconocidos.isEmpty(), "Archivos fuera de las capas:\n  " + String.join("\n  ", desconocidos));
    }
}
