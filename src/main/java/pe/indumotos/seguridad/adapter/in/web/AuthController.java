package pe.indumotos.seguridad.adapter.in.web;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.http.ResponseEntity;
import pe.indumotos.seguridad.adapter.out.persistence.JdbcTokenRevocationRepository;
import pe.indumotos.seguridad.adapter.out.persistence.SesionRenovableRepository;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import pe.indumotos.seguridad.application.service.PermisoService;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AuthenticationManager authentication;
    private final JwtEncoder encoder;
    private final pe.indumotos.seguridad.application.service.PermisoService permisos;
    private final JdbcTokenRevocationRepository revocados;
    private final JdbcTemplate jdbc;
    private final SesionRenovableRepository sesiones;
    private final boolean cookieSegura;

    public AuthController(AuthenticationManager authentication, JwtEncoder encoder,
        pe.indumotos.seguridad.application.service.PermisoService permisos,
        JdbcTokenRevocationRepository revocados, JdbcTemplate jdbc,
        SesionRenovableRepository sesiones, @Value("${AUTH_COOKIE_SECURE:true}") boolean cookieSegura) {
        this.authentication = authentication;
        this.encoder = encoder;
        this.permisos = permisos;
        this.revocados = revocados;
        this.jdbc = jdbc;
        this.sesiones = sesiones;
        this.cookieSegura = cookieSegura;
    }

    public record LoginRequest(@NotBlank String nombreUsuario, @NotBlank String clave) {}
    public record LoginResponse(String accessToken, String tokenType, long expiresIn) {}

    @GetMapping("/me")
    public pe.indumotos.seguridad.application.service.PermisoService.Accesos me(
        org.springframework.security.core.Authentication authentication) {
        return permisos.consultarPropios(authentication.getName());
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(JwtAuthenticationToken authentication, HttpServletResponse response) {
        revocados.revocar(authentication.getToken().getTokenValue(),
            authentication.getToken().getExpiresAt());
        var sid = authentication.getToken().getClaimAsString("sid");
        if (sid != null) sesiones.revocar(UUID.fromString(sid), Instant.now());
        cookie(response, "", 0);
        return ResponseEntity.noContent().build();
    }

    /** Límite de intentos fallidos (se inyecta; por defecto uno propio para pruebas unitarias). */
    private pe.indumotos.shared.security.IntentosLogin intentos = new pe.indumotos.shared.security.IntentosLogin();

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    void setIntentos(pe.indumotos.shared.security.IntentosLogin intentos) { this.intentos = intentos; }

    public LoginResponse login(LoginRequest request, HttpServletResponse response) {
        return login(request, null, response);
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request, jakarta.servlet.http.HttpServletRequest http,
                               HttpServletResponse response) {
        String usuario = request.nombreUsuario().trim().toLowerCase(java.util.Locale.ROOT);
        String ip = ipCliente(http);
        intentos.comprobar(usuario, ip);
        org.springframework.security.core.Authentication result;
        try {
            result = authentication.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(usuario, request.clave()));
        } catch (org.springframework.security.core.AuthenticationException e) {
            intentos.registrarFallo(usuario, ip);
            throw e;
        }
        intentos.registrarExito(usuario);
        // La contraseña inicial o temporal que entregó Administración deja de servir si venció sin reemplazarse.
        var temporal = jdbc.query("SELECT u.debe_cambiar_clave, u.clave_temporal_vence, r.codigo FROM usuario u " +
            "JOIN rol r ON r.id_rol=u.id_rol WHERE u.nombre_usuario=?",
            rs -> rs.next() ? new Object[] {pe.indumotos.seguridad.domain.PoliticaClave.cambioPendiente(
                rs.getBoolean(1), rs.getString(3)), rs.getObject(2, java.time.OffsetDateTime.class)} : null, result.getName());
        if (temporal != null && Boolean.TRUE.equals(temporal[0])
            && pe.indumotos.seguridad.domain.PoliticaClave.vencida((java.time.OffsetDateTime) temporal[1]))
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.FORBIDDEN,
                pe.indumotos.seguridad.domain.PoliticaClave.MENSAJE_VENCIDA);
        Instant now = Instant.now();
        long seconds = 900;
        Long version = jdbc.queryForObject("SELECT sesion_version FROM usuario WHERE nombre_usuario=?",
            Long.class, result.getName());
        if (version == null) throw new org.springframework.security.authentication.BadCredentialsException("Cuenta no disponible");
        var refresh = sesiones.crear(result.getName(), version, now);
        cookie(response, refresh, 8 * 60 * 60);
        return emitir(result.getName(), version, now, refresh, 900);
    }

    @PostMapping("/refresh")
    public LoginResponse refresh(@CookieValue(name = "indumotos_refresh", required = false) String refresh,
        @RequestHeader(name = "X-Indumotos-Refresh", required = false) String comprobacion,
        HttpServletResponse response) {
        if (!"1".equals(comprobacion)) throw new org.springframework.security.authentication.BadCredentialsException("Renovación inválida");
        var sesion = sesiones.renovar(refresh, Instant.now());
        if (sesion == null) {
            cookie(response, "", 0);
            throw new org.springframework.security.authentication.BadCredentialsException("Sesión vencida");
        }
        cookie(response, sesion.token(), Math.max(0, sesion.limite().getEpochSecond() - Instant.now().getEpochSecond()));
        var ahora = Instant.now();
        long segundos = Math.min(900, Math.max(1, sesion.limite().getEpochSecond() - ahora.getEpochSecond()));
        return emitir(sesion.usuario(), sesion.version(), ahora, sesion.token(), segundos);
    }

    private LoginResponse emitir(String usuario, long version, Instant now, String refresh, long seconds) {
        // El identificador de familia permite cerrar todas las renovaciones de esta sesión.
        UUID familia = sesiones.familia(refresh);
        var claims = JwtClaimsSet.builder().issuer("https://indumotos.local").subject(usuario)
            .issuedAt(now).expiresAt(now.plus(seconds, ChronoUnit.SECONDS))
            .id(UUID.randomUUID().toString()).claim("cv", version).claim("sid", familia.toString()).build();
        String token = encoder.encode(JwtEncoderParameters.from(
            JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        return new LoginResponse(token, "Bearer", seconds);
    }

    private void cookie(HttpServletResponse response, String valor, long segundos) {
        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from("indumotos_refresh", valor)
            .httpOnly(true).secure(cookieSegura).sameSite("Strict").path("/api/v1/auth")
            .maxAge(segundos).build().toString());
    }

    /**
     * IP real de quien inicia sesión. Detrás de Nginx y el gateway, todos llegan con una IP interna;
     * solo entonces se confía en X-Real-IP (lo pone Nginx), para que nadie de afuera pueda falsificarla.
     */
    static String ipCliente(jakarta.servlet.http.HttpServletRequest http) {
        if (http == null) return null;
        String remota = http.getRemoteAddr();
        String real = http.getHeader("X-Real-IP");
        if (real != null && !real.isBlank() && esInterna(remota)) return real.trim();
        return remota;
    }

    private static boolean esInterna(String ip) {
        try {
            var direccion = java.net.InetAddress.getByName(ip);
            return direccion.isLoopbackAddress() || direccion.isSiteLocalAddress();
        } catch (Exception e) {
            return false;
        }
    }

    @ExceptionHandler(pe.indumotos.shared.security.IntentosLogin.Bloqueado.class)
    public org.springframework.http.ResponseEntity<java.util.Map<String, Object>> demasiadosIntentos(
        pe.indumotos.shared.security.IntentosLogin.Bloqueado e) {
        long minutos = Math.max(1, (e.segundos() + 59) / 60);
        return org.springframework.http.ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
            .header(HttpHeaders.RETRY_AFTER, String.valueOf(e.segundos()))
            .body(java.util.Map.of("error", "Demasiados intentos. Espera " + minutos + (minutos == 1 ? " minuto" : " minutos")
                + " o pide ayuda a Administración.", "esperaSegundos", e.segundos()));
    }

    @ExceptionHandler(org.springframework.web.server.ResponseStatusException.class)
    public org.springframework.http.ResponseEntity<java.util.Map<String, String>> rechazado(
        org.springframework.web.server.ResponseStatusException e) {
        return org.springframework.http.ResponseEntity.status(e.getStatusCode())
            .body(java.util.Map.of("error", e.getReason() == null ? "Solicitud inválida" : e.getReason()));
    }

    @ExceptionHandler(org.springframework.security.core.AuthenticationException.class)
    public org.springframework.http.ResponseEntity<java.util.Map<String, String>> credencialesInvalidas() {
        return org.springframework.http.ResponseEntity.status(HttpStatus.UNAUTHORIZED)
            .body(java.util.Map.of("error", "Credenciales inválidas o cuenta inactiva"));
    }
}
