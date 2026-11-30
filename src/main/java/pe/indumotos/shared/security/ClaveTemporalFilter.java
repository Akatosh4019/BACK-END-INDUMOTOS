package pe.indumotos.shared.security;

import java.io.IOException;
import java.util.Set;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Si Administración restableció la contraseña, la cuenta solo puede consultar su sesión y su perfil,
 * cambiar la contraseña o salir. Todo lo demás responde 403 hasta que la reemplace por una propia.
 */
public class ClaveTemporalFilter extends OncePerRequestFilter {
    public static final String AUTORIDAD = "CLAVE_TEMPORAL";
    private static final Set<String> PERMITIDAS = Set.of(
        "GET /api/v1/auth/me", "GET /api/v1/auth/perfil", "PUT /api/v1/auth/perfil/clave",
        "POST /api/v1/auth/logout", "POST /api/v1/auth/login", "POST /api/v1/auth/refresh");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
        throws ServletException, IOException {
        var actual = SecurityContextHolder.getContext().getAuthentication();
        boolean pendiente = actual != null && actual.getAuthorities().stream()
            .anyMatch(a -> AUTORIDAD.equals(a.getAuthority()));
        if (pendiente && !PERMITIDAS.contains(request.getMethod() + " " + request.getRequestURI())) {
            response.setStatus(HttpStatus.FORBIDDEN.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");
            response.getWriter().write("{\"error\":\"Debes cambiar tu contraseña temporal antes de continuar\"}");
            return;
        }
        chain.doFilter(request, response);
    }
}
