package pe.indumotos.inventario.adapter.in.web;

import java.util.Map;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import pe.indumotos.inventario.application.port.in.RegistroGuiaUseCase;
import pe.indumotos.inventario.application.port.in.RegistrarMotocicletaUseCase;

@RestController
@RequestMapping("/api/v1/llegadas/{id}/registro")
public class RegistroGuiaController {
    private final RegistroGuiaUseCase registro;
    public RegistroGuiaController(RegistroGuiaUseCase registro) { this.registro = registro; }

    @GetMapping
    public RegistroGuiaUseCase.Estado consultar(@PathVariable long id) { return registro.consultar(id); }

    @PutMapping("/borradores/{posicion}")
    public RegistroGuiaUseCase.Estado guardar(@PathVariable long id, @PathVariable int posicion,
        @RequestBody RegistroGuiaUseCase.Borrador borrador, Authentication usuario,
        @RequestHeader(value = "If-Match", required = false) String ifMatch) {
        return registro.guardar(id,posicion,borrador,usuario.getName(),versionEsperada(ifMatch));
    }

    /** If-Match: "abc", W/"abc" o abc → abc; sin encabezado o "*" → sin comprobación de versión. */
    static String versionEsperada(String ifMatch) {
        if (ifMatch == null || ifMatch.isBlank() || ifMatch.trim().equals("*")) return null;
        String valor = ifMatch.trim();
        if (valor.startsWith("W/")) valor = valor.substring(2);
        if (valor.length() >= 2 && valor.startsWith("\"") && valor.endsWith("\"")) valor = valor.substring(1, valor.length() - 1);
        return valor;
    }

    @PostMapping("/finalizar")
    public RegistroGuiaUseCase.Estado finalizar(@PathVariable long id, @Valid @RequestBody AlmacenRecepcion datos,
        Authentication usuario) {
        return registro.finalizar(id,datos.almacenId(),usuario.getName());
    }

    public record AlmacenRecepcion(@NotNull @Positive Long almacenId) {}

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String,String>> error(ResponseStatusException ex) {
        return ResponseEntity.status(ex.getStatusCode()).body(Map.of("error",ex.getReason()));
    }

    @ExceptionHandler(RegistrarMotocicletaUseCase.DatosInvalidos.class)
    public ResponseEntity<Map<String,Object>> fichaInvalida(RegistrarMotocicletaUseCase.DatosInvalidos ex) {
        return ResponseEntity.badRequest().body(Map.of("error","Corrige un borrador antes de finalizar.",
            "errores",ex.errores()));
    }

    @ExceptionHandler(RegistrarMotocicletaUseCase.ChasisDuplicado.class)
    public ResponseEntity<Map<String,String>> chasisDuplicado() {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error",
            "Un chasis ya está registrado. Revisa los borradores de esta guía."));
    }
}
