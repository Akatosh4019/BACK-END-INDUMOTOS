package pe.indumotos.application.catalogo;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.io.ByteArrayInputStream;
import javax.imageio.ImageIO;
class FotosReferenciaCatalogoTest {
 @Test void todasLasReferenciasTienenImagenLegible() throws Exception {
  assertEquals(24,FotosReferenciaCatalogo.referencias().size());
  for(var r:FotosReferenciaCatalogo.referencias()) {
   var bytes=FotosReferenciaCatalogo.buscar(r.marca(),r.modelo(),r.color()).orElseThrow();
   var imagen=ImageIO.read(new ByteArrayInputStream(bytes));assertNotNull(imagen);assertEquals(640,imagen.getWidth());assertEquals(440,imagen.getHeight());
  }
 }
 @Test void noCruzaMarcasModelosNiColores() {
  assertTrue(FotosReferenciaCatalogo.buscar("RONCO","PANTERA 200S","NEGRO AMARILLO").isPresent());
  assertTrue(FotosReferenciaCatalogo.buscar("RONCO","PANTERA 200S","AZUL").isEmpty());
  assertTrue(FotosReferenciaCatalogo.buscar("ARMOT","PANTERA 200S","NEGRO AMARILLO").isEmpty());
  assertTrue(FotosReferenciaCatalogo.buscar("RONCO","TR 150TERRA","PLATA ROJO").isPresent());
 }
}
