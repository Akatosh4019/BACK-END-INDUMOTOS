package pe.indumotos;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Reglas de la arquitectura hexagonal, comprobadas sobre el código fuente.
 * Si una prueba falla, el mensaje indica el archivo y el import que rompe la regla.
 *
 * <pre>
 * pe.indumotos.&lt;modulo&gt;
 *   domain                 reglas y modelos puros (sin Spring, sin adaptadores)
 *   application.port.in    casos de uso que ofrece el módulo
 *   application.port.out   lo que el módulo necesita de afuera (BD, otros módulos)
 *   application.service    implementación de los casos de uso
 *   adapter.in.web         controladores REST
 *   adapter.out.*          JDBC, servicios externos, otros módulos
 * </pre>
 */
class ArquitecturaHexagonalTest {
    private static final Path RAIZ = Path.of("src/main/java/pe/indumotos");
    /** Módulos ya migrados por completo: su capa de aplicación no conoce SQL ni HTTP. */
    private static final Set<String> MODULOS_COMPLETOS = Set.of("ventas");
    private static final Pattern IMPORT = Pattern.compile("^import\\s+(?:static\\s+)?([\\w.]+)", Pattern.MULTILINE);

    private record Fuente(Path ruta, String modulo, String capa, List<String> imports) {}

    private static List<Fuente> fuentes() throws IOException {
        try (Stream<Path> archivos = Files.walk(RAIZ)) {
            var lista = new ArrayList<Fuente>();
            for (Path ruta : archivos.filter(p -> p.toString().endsWith(".java")).toList()) {
                Path relativa = RAIZ.relativize(ruta);
                if (relativa.getNameCount() < 3) continue;
                String capa = relativa.subpath(1, relativa.getNameCount() - 1).toString().replace('\\', '/').replace('/', '.');
                var imports = new ArrayList<String>();
                var m = IMPORT.matcher(Files.readString(ruta));
                while (m.find()) imports.add(m.group(1));
                lista.add(new Fuente(relativa, relativa.getName(0).toString(), capa, imports));
            }
            return lista;
        }
    }

    private static void verificar(String regla, java.util.function.Predicate<Fuente> aplica,
                                  java.util.function.Predicate<String> prohibido) throws IOException {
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
    void elDominioNoDependeDeFrameworksNiDeOtrasCapas() throws IOException {
        verificar("El dominio debe ser Java puro", f -> f.capa().startsWith("domain"),
            i -> i.startsWith("org.springframework") || esCapa(i, "application") || esCapa(i, "adapter"));
    }

    @Test
    void laAplicacionNoConoceLosAdaptadores() throws IOException {
        verificar("application no puede importar adapter", f -> f.capa().startsWith("application"),
            i -> esCapa(i, "adapter"));
    }

    @Test
    void enModulosCompletosLaAplicacionNoConoceSqlNiHttp() throws IOException {
        verificar("application de un módulo completo no usa JDBC ni web",
            f -> MODULOS_COMPLETOS.contains(f.modulo()) && f.capa().startsWith("application"),
            i -> i.startsWith("org.springframework.jdbc") || i.startsWith("org.springframework.web")
                || i.startsWith("java.sql") || i.startsWith("jakarta.servlet"));
    }

    @Test
    void enModulosCompletosLosControladoresSoloUsanPuertosDeEntrada() throws IOException {
        verificar("adapter.in de un módulo completo usa application.port.in, no los servicios",
            f -> MODULOS_COMPLETOS.contains(f.modulo()) && f.capa().startsWith("adapter.in"),
            i -> esCapa(i, "application.service") || esCapa(i, "application.port.out"));
    }

    @Test
    void losAdaptadoresDeEntradaNoUsanLosDeSalida() throws IOException {
        verificar("adapter.in no puede importar adapter.out", f -> f.capa().startsWith("adapter.in"),
            i -> esCapa(i, "adapter.out"));
    }

    @Test
    void cadaArchivoVaEnUnaCapaConocida() throws IOException {
        var desconocidos = fuentes().stream()
            .filter(f -> !f.capa().matches("domain|application\\.(service|port\\.(in|out))|adapter\\.(in|out)(\\.\\w+)*"
                + "|security|config"))
            .map(f -> f.ruta() + " (" + f.capa() + ")").toList();
        assertTrue(desconocidos.isEmpty(), "Archivos fuera de las capas:\n  " + String.join("\n  ", desconocidos));
    }
}
