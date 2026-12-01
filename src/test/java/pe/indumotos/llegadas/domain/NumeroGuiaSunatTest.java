package pe.indumotos.llegadas.domain;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** Misma regla que el aplicativo móvil (GuideRules.guideNumber). */
class NumeroGuiaSunatTest {

    @Test
    void normalizaSerieYCorrelativo() {
        assertEquals("T001-00012345", NumeroGuiaSunat.normalizar("t001-12345"));
        assertEquals("EG07-00000123", NumeroGuiaSunat.normalizar(" EG07-123 "));
        assertEquals("0001-12345678", NumeroGuiaSunat.normalizar("0001-12345678"));
        // Escrita distinto, la misma guía queda igual (el índice único detecta la repetida).
        assertEquals(NumeroGuiaSunat.normalizar("T001-12345"), NumeroGuiaSunat.normalizar("t001-0012345"));
    }

    @Test
    void rechazaLoQueNoEsSunat() {
        for (String valor : new String[] {null, "", "GR-2026-0118", "GUIA-DEMO-001", "T01-1", "T0001-1",
            "T001-123456789", "T001-0", "T001_123", "T-001-1", "Ñ001-1"})
            assertNull(NumeroGuiaSunat.normalizar(valor), String.valueOf(valor));
    }
}
