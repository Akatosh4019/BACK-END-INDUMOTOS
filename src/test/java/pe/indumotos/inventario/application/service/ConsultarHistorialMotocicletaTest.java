package pe.indumotos.inventario.application.service;

import pe.indumotos.inventario.application.port.in.ConsultarHistorialMotocicletaUseCase;import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.time.*;
import org.junit.jupiter.api.Test;
import pe.indumotos.inventario.application.port.out.HistorialMotocicletaRepository;
import pe.indumotos.shared.domain.ReglaNegocioException;
import pe.indumotos.shared.domain.ReglaNegocioException.Motivo;
class ConsultarHistorialMotocicletaTest {
 @Test void validaAntesDeConsultarDatos(){
  var repo=mock(HistorialMotocicletaRepository.class);var servicio=new ConsultarHistorialMotocicleta(repo);
  assertEquals(Motivo.INVALIDO,assertThrows(ReglaNegocioException.class,()->servicio.consultar(0,null,null,0,20)).motivo());
  assertThrows(ReglaNegocioException.class,()->servicio.consultar(1,null,null,-1,20));
  assertThrows(ReglaNegocioException.class,()->servicio.consultar(1,null,null,0,101));
  assertThrows(ReglaNegocioException.class,()->servicio.consultar(1,null,null,Integer.MAX_VALUE,100));
  assertThrows(ReglaNegocioException.class,()->servicio.consultar(1,LocalDate.of(2026,11,24),LocalDate.of(2026,11,23),0,20));
  verifyNoInteractions(repo);
 }
 @Test void convierteFechasADiasCompletosEnPeru(){
  var repo=mock(HistorialMotocicletaRepository.class);var u=new ConsultarHistorialMotocicletaUseCase.Unidad(1,"DEMO0042","Marca","Modelo","Azul");when(repo.buscarUnidad(1)).thenReturn(u);
  new ConsultarHistorialMotocicleta(repo).consultar(1,LocalDate.of(2026,11,23),LocalDate.of(2026,11,23),0,20);
  verify(repo).consultar(u,OffsetDateTime.parse("2026-11-23T00:00:00-05:00"),OffsetDateTime.parse("2026-11-24T00:00:00-05:00"),0,20);
 }
 @Test void devuelve404SiNoExiste(){var repo=mock(HistorialMotocicletaRepository.class);assertEquals(Motivo.NO_ENCONTRADO,assertThrows(ReglaNegocioException.class,()->new ConsultarHistorialMotocicleta(repo).consultar(99,null,null,0,20)).motivo());}
}
