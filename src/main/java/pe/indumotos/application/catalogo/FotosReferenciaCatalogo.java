package pe.indumotos.application.catalogo;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.core.io.ClassPathResource;
import com.fasterxml.jackson.databind.ObjectMapper;

/** Fotografías extraídas del catálogo facilitado por el equipo, asociadas a una combinación exacta. */
public final class FotosReferenciaCatalogo {
    public record Referencia(String marca,String modelo,String color,String archivo) {}
    private static final List<Referencia> INDICE = cargarIndice();
    private FotosReferenciaCatalogo() {}
    private static List<Referencia> cargarIndice() {
        try(var stream=new ClassPathResource("catalogo/fotos/indice.json").getInputStream()) {
            return List.of(new ObjectMapper().readValue(stream,Referencia[].class));
        } catch(IOException e) { throw new IllegalStateException("No se pudo leer el índice de fotos del catálogo",e); }
    }
    public static List<Referencia> referencias() { return INDICE; }
    public static Optional<byte[]> buscar(String marca,String modelo,String color) {
        var encontrada=INDICE.stream().filter(r->igual(r.marca(),marca)&&igual(r.modelo(),modelo)&&igual(r.color(),color)).findFirst();
        if(encontrada.isEmpty())return Optional.empty();
        String archivo=encontrada.get().archivo();
        if(!archivo.matches("moto-[0-9]{2}\\.(jpg|png)"))throw new IllegalStateException("Nombre de foto no válido");
        try(var stream=new ClassPathResource("catalogo/fotos/"+archivo).getInputStream()) { return Optional.of(stream.readAllBytes()); }
        catch(IOException e) { throw new IllegalStateException("No se pudo cargar la foto de referencia",e); }
    }
    private static boolean igual(String a,String b) { return a!=null&&b!=null&&a.trim().toUpperCase(Locale.ROOT).equals(b.trim().toUpperCase(Locale.ROOT)); }
}
