package pe.indumotos.shared.adapter.in.web;

import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import pe.indumotos.shared.domain.ReglaNegocioException;

/** Adaptador web común: traduce una regla del negocio incumplida a una respuesta HTTP {"error": "..."}. */
@RestControllerAdvice
public class ManejadorReglasNegocio {
    @ExceptionHandler(ReglaNegocioException.class)
    public ResponseEntity<Map<String, String>> regla(ReglaNegocioException ex) {
        return ResponseEntity.status(estado(ex.motivo())).body(Map.of("error", ex.getMessage()));
    }

    public static HttpStatus estado(ReglaNegocioException.Motivo motivo) {
        return switch (motivo) {
            case INVALIDO -> HttpStatus.BAD_REQUEST;
            case PROHIBIDO -> HttpStatus.FORBIDDEN;
            case NO_ENCONTRADO -> HttpStatus.NOT_FOUND;
            case CONFLICTO -> HttpStatus.CONFLICT;
            case NO_PROCESABLE -> HttpStatus.UNPROCESSABLE_ENTITY;
            case NO_DISPONIBLE -> HttpStatus.SERVICE_UNAVAILABLE;
        };
    }
}
