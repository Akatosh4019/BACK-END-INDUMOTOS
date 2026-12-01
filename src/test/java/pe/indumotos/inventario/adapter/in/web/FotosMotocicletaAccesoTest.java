package pe.indumotos.inventario.adapter.in.web;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.*;
import org.springframework.context.annotation.*;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import pe.indumotos.inventario.application.port.in.FichaAmpliadaUseCase;
import pe.indumotos.inventario.application.port.in.FotosMotocicletaUseCase;
import pe.indumotos.inventario.domain.FichaAmpliada;
import pe.indumotos.inventario.domain.ReferenciaCatalogo;
import pe.indumotos.seguridad.application.service.PermisoService;
import pe.indumotos.shared.adapter.in.web.ManejadorReglasNegocio;
import pe.indumotos.shared.security.SecurityConfig;

class FotosMotocicletaAccesoTest {
    private AnnotationConfigWebApplicationContext context;
    private MockMvc mvc;
    private PermisoService permisos;
    private FotosMotocicletaUseCase fotos;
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
        @Bean FotosMotocicletaUseCase fotos() { return mock(FotosMotocicletaUseCase.class); }
        @Bean FichaAmpliadaUseCase fichas() { return mock(FichaAmpliadaUseCase.class); }
        @Bean FotosMotocicletaController controller(FotosMotocicletaUseCase fotos, FichaAmpliadaUseCase fichas) {
            return new FotosMotocicletaController(fotos, fichas);
        }
    }

    @BeforeEach
    void abrir() {
        context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.register(Config.class);
        context.refresh();
        permisos = context.getBean(PermisoService.class);
        fotos = context.getBean(FotosMotocicletaUseCase.class);
        fichas = context.getBean(FichaAmpliadaUseCase.class);
        var cuentas = context.getBean(pe.indumotos.seguridad.application.port.out.CuentaAccesoRepository.class);
        when(cuentas.credenciales("rhuaman")).thenReturn(java.util.Optional.of(
            new pe.indumotos.seguridad.application.port.out.CuentaAccesoRepository.Credenciales("rhuaman", "no-usada", true, "INVENTARIOS")));
        when(cuentas.versionSesion("rhuaman")).thenReturn(0L);
        when(context.getBean(JwtDecoder.class).decode("token-demo")).thenReturn(Jwt.withTokenValue("token-demo")
            .header("alg", "HS256").subject("rhuaman").claim("cv", 0L)
            .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(900)).build());
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(context.getBean(FilterChainProxy.class)).build();
        when(fichas.consultar(7)).thenReturn(new FichaAmpliadaUseCase.Ficha(FichaAmpliada.vacia(), ReferenciaCatalogo.vacia(),
            List.of(new FotosMotocicletaUseCase.Foto(1, "image/png", 10, java.time.OffsetDateTime.now(), "Rosa Huamán Torres")),
            null, null, null));
    }

    @AfterEach
    void cerrar() { if (context != null) context.close(); }

    private static final MockMultipartFile IMAGEN = new MockMultipartFile("imagen", "imagen.png", "image/png", new byte[] {1, 2});

    @Test
    void verLasFotosExigePermisoDeInventario() throws Exception {
        mvc.perform(get("/api/v1/motocicletas/7/fotos/1")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/motocicletas/7/fotos/1").header("Authorization", "Bearer token-demo")).andExpect(status().isForbidden());
        when(permisos.permitido("rhuaman", "INVENTARIO_CONSULTAR")).thenReturn(true);
        when(fotos.contenido(7, 1)).thenReturn(new FotosMotocicletaUseCase.Contenido("image/png", new byte[] {9}));
        mvc.perform(get("/api/v1/motocicletas/7/fotos/1").header("Authorization", "Bearer token-demo"))
            .andExpect(status().isOk()).andExpect(content().contentType("image/png"))
            .andExpect(header().string("Cache-Control", "no-store"));
    }

    @Test
    void adjuntarYQuitarExigenFichasEditar() throws Exception {
        when(permisos.permitido("rhuaman", "INVENTARIO_CONSULTAR")).thenReturn(true);
        mvc.perform(multipart("/api/v1/motocicletas/7/fotos").file(IMAGEN).header("Authorization", "Bearer token-demo"))
            .andExpect(status().isForbidden());
        mvc.perform(delete("/api/v1/motocicletas/7/fotos/1").header("Authorization", "Bearer token-demo"))
            .andExpect(status().isForbidden());
        verifyNoInteractions(fotos);
    }

    @Test
    void adjuntarRespondeLaFichaConSusFotos() throws Exception {
        when(permisos.permitido("rhuaman", "FICHAS_EDITAR")).thenReturn(true);
        mvc.perform(multipart("/api/v1/motocicletas/7/fotos").file(IMAGEN).header("Authorization", "Bearer token-demo"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.fotos[0].id").value(1))
            .andExpect(jsonPath("$.fotos[0].autor").value("Rosa Huamán Torres"));
        verify(fotos).agregar(eq(7L), eq("image/png"), any(), eq("rhuaman"));
    }

    @Test
    void quitarRespondeLaFichaActualizada() throws Exception {
        when(permisos.permitido("rhuaman", "FICHAS_EDITAR")).thenReturn(true);
        mvc.perform(delete("/api/v1/motocicletas/7/fotos/1").header("Authorization", "Bearer token-demo"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.fotos").isArray());
        verify(fotos).quitar(7, 1, "rhuaman");
    }
}
