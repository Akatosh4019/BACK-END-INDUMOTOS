package pe.indumotos.inventario.adapter.in.web;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.Instant;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.*;
import org.springframework.context.annotation.*;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import pe.indumotos.inventario.application.port.in.FichaAmpliadaUseCase;
import pe.indumotos.inventario.domain.FichaAmpliada;
import pe.indumotos.seguridad.application.service.PermisoService;
import pe.indumotos.shared.adapter.in.web.ManejadorReglasNegocio;
import pe.indumotos.shared.domain.ReglaNegocioException;
import pe.indumotos.shared.security.SecurityConfig;

class FichaAmpliadaAccesoTest {
    private AnnotationConfigWebApplicationContext context;
    private MockMvc mvc;
    private PermisoService permisos;
    private FichaAmpliadaUseCase fichas;

    @Configuration @EnableWebMvc @EnableWebSecurity @Import({SecurityConfig.class, ManejadorReglasNegocio.class})
    static class Config {
        @Bean pe.indumotos.seguridad.application.port.out.CuentaAccesoRepository cuentas() {
            return mock(pe.indumotos.seguridad.application.port.out.CuentaAccesoRepository.class);
        }
        @Bean PermisoService permisos() { return mock(PermisoService.class); }
        @Bean JwtDecoder decoder() { return mock(JwtDecoder.class); }
        @Bean pe.indumotos.seguridad.adapter.out.persistence.SesionRenovableRepository sesiones() {
            return mock(pe.indumotos.seguridad.adapter.out.persistence.SesionRenovableRepository.class);
        }
        @Bean FichaAmpliadaUseCase fichas() { return mock(FichaAmpliadaUseCase.class); }
        @Bean FichaAmpliadaController controller(FichaAmpliadaUseCase fichas) { return new FichaAmpliadaController(fichas); }
    }

    @BeforeEach
    void abrir() {
        context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.register(Config.class);
        context.refresh();
        permisos = context.getBean(PermisoService.class);
        fichas = context.getBean(FichaAmpliadaUseCase.class);
        var cuentas = context.getBean(pe.indumotos.seguridad.application.port.out.CuentaAccesoRepository.class);
        when(cuentas.credenciales("rhuaman")).thenReturn(java.util.Optional.of(
            new pe.indumotos.seguridad.application.port.out.CuentaAccesoRepository.Credenciales("rhuaman", "no-usada", true, "INVENTARIOS")));
        when(cuentas.versionSesion("rhuaman")).thenReturn(0L);
        when(context.getBean(JwtDecoder.class).decode("token-demo")).thenReturn(Jwt.withTokenValue("token-demo")
            .header("alg", "HS256").subject("rhuaman").claim("cv", 0L)
            .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(900)).build());
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(context.getBean(FilterChainProxy.class)).build();
    }

    @AfterEach
    void cerrar() { if (context != null) context.close(); }

    private static final pe.indumotos.inventario.domain.ReferenciaCatalogo REFERENCIA =
        pe.indumotos.inventario.domain.ReferenciaCatalogo.de("COMBUSTION", 149, "Mecánica de 5 velocidades");

    @Test
    void elHistorialSeConsultaConPermisoDeInventario() throws Exception {
        when(permisos.permitido("rhuaman", "INVENTARIO_CONSULTAR")).thenReturn(true);
        when(fichas.historial(7)).thenReturn(java.util.List.of(new FichaAmpliadaUseCase.Cambio(
            new FichaAmpliada(2026, null, null, null, null, 1), "Rosa Huamán Torres", OffsetDateTime.now())));
        mvc.perform(get("/api/v1/motocicletas/7/ficha-ampliada/historial").header("Authorization", "Bearer token-demo"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].actor").value("Rosa Huamán Torres"))
            .andExpect(jsonPath("$[0].datos.anio").value(2026));
    }

    private static final String CUERPO = """
        {"anio":2026,"cilindrada":150,"transmision":"Manual","combustible":"Gasolina","descripcion":"Prueba","version":0}""";

    @Test
    void consultarExigeSesionYPermisoDeInventario() throws Exception {
        mvc.perform(get("/api/v1/motocicletas/7/ficha-ampliada")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/motocicletas/7/ficha-ampliada").header("Authorization", "Bearer token-demo"))
            .andExpect(status().isForbidden());
        verifyNoInteractions(fichas);
    }

    @Test
    void entregaLaFichaConSuVersion() throws Exception {
        when(permisos.permitido("rhuaman", "INVENTARIO_CONSULTAR")).thenReturn(true);
        when(fichas.consultar(7)).thenReturn(new FichaAmpliadaUseCase.Ficha(
            new FichaAmpliada(2026, 150, "Manual", "Gasolina", null, 2), REFERENCIA, java.util.List.of(), "Rosa Huamán Torres",
            OffsetDateTime.parse("2026-11-30T10:00:00-05:00"), null));
        mvc.perform(get("/api/v1/motocicletas/7/ficha-ampliada").header("Authorization", "Bearer token-demo"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.datos.anio").value(2026))
            .andExpect(jsonPath("$.datos.version").value(2))
            .andExpect(jsonPath("$.actualizadoPor").value("Rosa Huamán Torres"))
            .andExpect(jsonPath("$.catalogo.cilindrada").value(149))
            .andExpect(jsonPath("$.catalogo.transmisionTipo").value("Manual"));
    }

    @Test
    void guardarExigeFichasEditar() throws Exception {
        when(permisos.permitido("rhuaman", "INVENTARIO_CONSULTAR")).thenReturn(true);
        mvc.perform(put("/api/v1/motocicletas/7/ficha-ampliada").header("Authorization", "Bearer token-demo")
                .contentType(MediaType.APPLICATION_JSON).content(CUERPO))
            .andExpect(status().isForbidden());
        verifyNoInteractions(fichas);
    }

    @Test
    void guardaConElActorDeLaSesion() throws Exception {
        when(permisos.permitido("rhuaman", "FICHAS_EDITAR")).thenReturn(true);
        when(fichas.guardar(eq(7L), any(), eq("rhuaman"))).thenReturn(new FichaAmpliadaUseCase.Ficha(
            new FichaAmpliada(2026, 150, "Manual", "Gasolina", "Prueba", 1), REFERENCIA, java.util.List.of(), "Rosa Huamán Torres", OffsetDateTime.now(), null));
        mvc.perform(put("/api/v1/motocicletas/7/ficha-ampliada").header("Authorization", "Bearer token-demo")
                .contentType(MediaType.APPLICATION_JSON).content(CUERPO))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.datos.version").value(1));
        verify(fichas).guardar(7, new FichaAmpliada(2026, 150, "Manual", "Gasolina", "Prueba", 0), "rhuaman");
    }

    @Test
    void unaVersionVencidaResponde409ConMensaje() throws Exception {
        when(permisos.permitido("rhuaman", "FICHAS_EDITAR")).thenReturn(true);
        when(fichas.guardar(eq(7L), any(), eq("rhuaman")))
            .thenThrow(ReglaNegocioException.conflicto("Otra persona cambió esta ficha."));
        mvc.perform(put("/api/v1/motocicletas/7/ficha-ampliada").header("Authorization", "Bearer token-demo")
                .contentType(MediaType.APPLICATION_JSON).content(CUERPO))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.error").value("Otra persona cambió esta ficha."));
    }
}
