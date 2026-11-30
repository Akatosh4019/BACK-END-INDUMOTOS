package pe.indumotos.shared.security;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class IntentosLoginTest {
    /** Reloj que se puede adelantar en las pruebas. */
    static class RelojMovible extends Clock {
        Instant ahora = Instant.parse("2026-11-29T10:00:00Z");
        void avanzar(Duration d) { ahora = ahora.plus(d); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return ahora; }
    }

    private final RelojMovible reloj = new RelojMovible();
    private final IntentosLogin intentos = new IntentosLogin(reloj);

    @Test
    void cincoFallosBloqueanLaCuentaCincoMinutos() {
        for (int i = 0; i < 4; i++) intentos.registrarFallo("ana", "10.0.0." + i);
        assertDoesNotThrow(() -> intentos.comprobar("ana", "10.0.0.9"));
        intentos.registrarFallo("ANA ", "10.0.0.5");
        var e = assertThrows(IntentosLogin.Bloqueado.class, () -> intentos.comprobar("ana", "10.0.0.9"));
        assertTrue(e.segundos() > 290 && e.segundos() <= 300);
        reloj.avanzar(Duration.ofMinutes(5));
        assertDoesNotThrow(() -> intentos.comprobar("ana", "10.0.0.9"));
    }

    @Test
    void otraCuentaNoSeBloqueaPorLosFallosDeAna() {
        for (int i = 0; i < 5; i++) intentos.registrarFallo("ana", "10.0.0.1");
        assertDoesNotThrow(() -> intentos.comprobar("beto", "10.0.0.2"));
    }

    @Test
    void elEquipoSeBloqueaRecienConVeinteFallos() {
        for (int i = 0; i < 19; i++) intentos.registrarFallo("usuario" + i, "192.168.1.20");
        assertDoesNotThrow(() -> intentos.comprobar("otra", "192.168.1.20"));
        intentos.registrarFallo("usuario19", "192.168.1.20");
        assertThrows(IntentosLogin.Bloqueado.class, () -> intentos.comprobar("otra", "192.168.1.20"));
    }

    @Test
    void losFallosViejosNoCuentanYUnIngresoCorrectoLimpia() {
        for (int i = 0; i < 4; i++) intentos.registrarFallo("ana", "10.0.0.1");
        reloj.avanzar(Duration.ofMinutes(16));
        intentos.registrarFallo("ana", "10.0.0.1");
        assertDoesNotThrow(() -> intentos.comprobar("ana", "10.0.0.1"));
        for (int i = 0; i < 3; i++) intentos.registrarFallo("ana", "10.0.0.1");
        intentos.registrarExito("ana");
        intentos.registrarFallo("ana", "10.0.0.1");
        assertDoesNotThrow(() -> intentos.comprobar("ana", "10.0.0.1"));
    }
}
