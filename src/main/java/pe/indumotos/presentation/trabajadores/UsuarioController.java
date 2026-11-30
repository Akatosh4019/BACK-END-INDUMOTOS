package pe.indumotos.presentation.trabajadores;

import pe.indumotos.application.seguridad.PoliticaClave;
import java.net.URI;
import java.util.Locale;
import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;
import pe.indumotos.application.trabajadores.DatosTrabajador;
import pe.indumotos.application.trabajadores.PoliticaSedes;
import pe.indumotos.application.trabajadores.SedesTrabajador;

@RestController
@RequestMapping("/api/v1/usuarios")
public class UsuarioController {
    private final JdbcTemplate jdbc;
    private final PasswordEncoder encoder;
    private final SedesTrabajador sedes;

    public UsuarioController(JdbcTemplate jdbc, PasswordEncoder encoder, SedesTrabajador sedes) {
        this.jdbc = jdbc;
        this.encoder = encoder;
        this.sedes = sedes;
    }

    public record CrearUsuario(@NotBlank @Size(max=180) String nombreCompleto,
        @NotBlank @Size(min=3, max=80) @Pattern(regexp="[A-Za-z0-9._-]+") String nombreUsuario,
        @NotBlank @Size(min=12, max=100) String clave,
        @NotBlank @Size(max=50) @Pattern(regexp="[A-Za-z_]+") String rolCodigo,
        Long tiendaId,
        @Pattern(regexp="|[A-Za-z0-9-]{5,20}") String documento,
        @Pattern(regexp="|[+0-9 -]{6,30}") String telefono,
        @Size(max=12) String tipoDocumento,
        @Size(max=160) String correo,
        @Size(max=10) List<Long> sedes,
        Long sedePrincipalId) {
        /** Constructor anterior (sin tipo de documento, correo ni sedes), usado por pruebas y clientes existentes. */
        public CrearUsuario(String nombreCompleto, String nombreUsuario, String clave, String rolCodigo,
                            Long tiendaId, String documento, String telefono) {
            this(nombreCompleto, nombreUsuario, clave, rolCodigo, tiendaId, documento, telefono, null, null, null, null);
        }
    }
    /** Contraseña temporal que Administración entrega al trabajador; deberá cambiarla al ingresar. */
    public record RestablecerClave(@NotBlank String clave) {} // largo y composición: PoliticaClave
    public record UsuarioCreado(Long id, String nombreCompleto, String nombreUsuario, String rolCodigo) {}
    public record UsuarioListado(Long id, String nombreCompleto, String nombreUsuario,
        String rolCodigo, String estado, Long tiendaId, String tiendaNombre, String documento,
        String sedePrincipal, int sedes, String revisarSedes) {}
    public record PaginaUsuarios(List<UsuarioListado> items, int pagina, int tamano, long totalElementos) {}
    /**
     * Rol que se puede elegir al crear una cuenta (roles activos de Roles y permisos), con sus reglas de sede
     * tomadas de {@link PoliticaSedes}: si trabaja por tienda, si la sede es obligatoria, de qué tipos
     * puede ser y si ve todas las sedes.
     */
    public record RolAsignable(String codigo, String nombre, String descripcion, boolean requiereTienda,
        int minimoSedes, int maximoSedes, List<String> tiposSede, boolean alcanceGlobal) {}

    static boolean requiereTienda(String rolCodigo) {
        return rolCodigo != null && PoliticaSedes.requiereTienda(rolCodigo);
    }

    public record Disponibilidad(String nombreUsuario, boolean disponible) {}

    /**
     * Avisa en el formulario de nuevo trabajador si el nombre de usuario ya está ocupado,
     * antes de guardar. La regla definitiva sigue siendo el índice único al crear.
     */
    @GetMapping("/disponibilidad")
    public Disponibilidad disponibilidad(@RequestParam String nombreUsuario) {
        String usuario = nombreUsuario.trim().toLowerCase(Locale.ROOT);
        Boolean ocupado = jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM usuario WHERE lower(nombre_usuario) = ?)",
            Boolean.class, usuario);
        return new Disponibilidad(usuario, !Boolean.TRUE.equals(ocupado));
    }

    /** Roles activos para el formulario de nuevo trabajador; Administración va al final. */
    @GetMapping("/roles")
    public List<RolAsignable> rolesAsignables() {
        return jdbc.query("SELECT codigo, nombre, descripcion FROM rol WHERE estado = 'ACTIVO' " +
            "ORDER BY (codigo = 'ADMIN'), id_rol",
            (rs, n) -> {
                var regla = PoliticaSedes.regla(rs.getString(1));
                return new RolAsignable(rs.getString(1), rs.getString(2), rs.getString(3),
                    requiereTienda(rs.getString(1)), regla.minimo(), regla.maximo(),
                    PoliticaSedes.tipos(rs.getString(1)), regla.alcanceGlobal());
            });
    }

    @GetMapping
    public PaginaUsuarios listar(@RequestParam(defaultValue = "") String buscar,
        @RequestParam(defaultValue = "") String rol,
        @RequestParam(defaultValue = "") String estado,
        @RequestParam(defaultValue = "0") long sede,
        @RequestParam(defaultValue = "0") int pagina,
        @RequestParam(defaultValue = "10") int tamano) {
        if (pagina < 0 || tamano != 10)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Página o tamaño no válidos");
        String filtro = buscar.trim();
        if (filtro.length() > 180)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Búsqueda demasiado larga");
        String filtroRol = rol.trim().toUpperCase(Locale.ROOT);
        String filtroEstado = estado.trim().toUpperCase(Locale.ROOT);
        if (filtroRol.length() > 50 || (!filtroEstado.isEmpty()
            && !filtroEstado.equals("ACTIVO") && !filtroEstado.equals("INACTIVO")))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Filtro no válido");
        String condiciones = " FROM usuario u JOIN rol r ON r.id_rol=u.id_rol "
            + "LEFT JOIN usuario_tienda ut ON ut.id_usuario=u.id_usuario "
            + "LEFT JOIN ubicacion ti ON ti.id_ubicacion=ut.id_tienda "
            + "LEFT JOIN usuario_sede sp ON sp.id_usuario=u.id_usuario AND sp.principal "
            + "LEFT JOIN ubicacion up ON up.id_ubicacion=sp.id_ubicacion "
            + "WHERE (? = '' OR strpos(lower(u.nombre_usuario), lower(?)) > 0 "
            + "OR strpos(lower(u.nombre_completo), lower(?)) > 0 "
            + "OR strpos(lower(coalesce(u.documento,'')), lower(?)) > 0 "
            + "OR strpos(lower(coalesce(u.correo,'')), lower(?)) > 0) "
            + "AND (? = '' OR r.codigo = ?) AND (? = '' OR u.estado = ?) "
            + "AND (? = 0 OR EXISTS(SELECT 1 FROM usuario_sede fs WHERE fs.id_usuario=u.id_usuario AND fs.id_ubicacion=?))";
        Object[] parametros = {filtro, filtro, filtro, filtro, filtro, filtroRol, filtroRol, filtroEstado, filtroEstado, sede, sede};
        Long total = jdbc.queryForObject("SELECT count(*)" + condiciones, Long.class, parametros);
        List<UsuarioListado> cuentas = jdbc.query(
            "SELECT u.id_usuario,u.nombre_completo,u.nombre_usuario,r.codigo,u.estado,ut.id_tienda,ti.nombre,u.documento," +
            "up.nombre,(SELECT count(*) FROM usuario_sede x WHERE x.id_usuario=u.id_usuario)," +
            "(SELECT string_agg(xu.tipo, ',') FROM usuario_sede x JOIN ubicacion xu ON xu.id_ubicacion=x.id_ubicacion " +
            "WHERE x.id_usuario=u.id_usuario AND xu.activo)"
                + condiciones + " ORDER BY u.nombre_usuario,u.id_usuario LIMIT ? OFFSET ?",
            (rs, row) -> new UsuarioListado(rs.getLong(1), rs.getString(2), rs.getString(3),
                rs.getString(4), rs.getString(5),rs.getObject(6,Long.class),rs.getString(7),rs.getString(8),
                rs.getString(9), rs.getInt(10), revisarSedes(rs.getString(4), rs.getString(11))),
            filtro, filtro, filtro, filtro, filtro, filtroRol, filtroRol, filtroEstado, filtroEstado, sede, sede,
            tamano, (long) pagina * tamano);
        return new PaginaUsuarios(cuentas, pagina, tamano, total == null ? 0 : total);
    }

    /** Motivo por el que la sede no cumple la regla del rol (cuentas anteriores a la regla), o null. */
    static String revisarSedes(String rol, String tipos) {
        return PoliticaSedes.validar(rol, tipos == null || tipos.isBlank() ? List.of() : List.of(tipos.split(",")));
    }

    @PostMapping
    @Transactional
    public ResponseEntity<UsuarioCreado> crear(@Valid @RequestBody CrearUsuario request,
        org.springframework.security.core.Authentication actor) {
        String rol = request.rolCodigo().trim().toUpperCase(Locale.ROOT);
        Long rolId = jdbc.query("SELECT id_rol FROM rol WHERE codigo = ? AND estado = 'ACTIVO'",
            rs -> rs.next() ? rs.getLong(1) : null, rol);
        if (rolId == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rol no válido o inactivo");
        // Sedes: lista nueva o, por compatibilidad, la tienda única de clientes anteriores.
        List<Long> sedesElegidas = request.sedes() != null && !request.sedes().isEmpty() ? request.sedes()
            : request.tiendaId() != null ? List.of(request.tiendaId()) : List.of();
        if (sedesElegidas.isEmpty() && PoliticaSedes.regla(rol).minimo() > 0)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                PoliticaSedes.requiereTienda(rol) ? "Elige la tienda donde trabajará" : "Elige la sede donde trabaja");
        String username = request.nombreUsuario().trim().toLowerCase(Locale.ROOT);
        var documento = DatosTrabajador.documento(request.tipoDocumento(), request.documento());
        String telefono = DatosTrabajador.telefonoObligatorio(request.telefono());
        String correo = DatosTrabajador.correoGmail(request.correo());
        PoliticaClave.validar(request.clave(), username, request.nombreCompleto());
        boolean debeCambiar = !PoliticaClave.esCuentaCompartida(rol);
        jdbc.queryForObject("SELECT set_config('indumotos.actor', ?, true)", String.class, actor.getName());
        // La contraseña inicial la conoce Administración: el trabajador deberá cambiarla al ingresar
        // (salvo la cuenta compartida de Vitrina, cuya contraseña gestiona Administración).
        Long id = jdbc.queryForObject("INSERT INTO usuario (id_rol, nombre_completo, nombre_usuario, clave_hash, " +
            "tipo_documento, documento, telefono, correo, id_creador, debe_cambiar_clave, clave_temporal_vence) " +
            "VALUES (?, ?, ?, ?, ?, ?, ?, ?, (SELECT id_usuario FROM usuario WHERE nombre_usuario=?), ?, ?) " +
            "RETURNING id_usuario", Long.class, rolId,
            request.nombreCompleto().trim(), username, encoder.encode(request.clave()),
            documento.tipo(), documento.numero(), telefono, correo,
            actor.getName(), debeCambiar, debeCambiar ? PoliticaClave.venceTemporal() : null);
        sedes.guardar(id, sedesElegidas, request.sedePrincipalId(), rol, actor.getName());
        return ResponseEntity.created(URI.create("/api/v1/usuarios/" + id))
            .body(new UsuarioCreado(id, request.nombreCompleto().trim(), username, rol));
    }

    /**
     * Administración asigna una contraseña temporal cuando el trabajador la olvidó.
     * Se cierran sus sesiones y deberá cambiarla al ingresar; queda en la bitácora sin guardar la clave.
     */
    @org.springframework.web.bind.annotation.PutMapping("/{id}/clave")
    @Transactional
    public ResponseEntity<Void> restablecerClave(@org.springframework.web.bind.annotation.PathVariable long id,
        @Valid @RequestBody RestablecerClave request, org.springframework.security.core.Authentication actor) {
        String[] cuenta = jdbc.query("SELECT u.nombre_usuario, r.codigo, u.nombre_completo FROM usuario u " +
            "JOIN rol r ON r.id_rol=u.id_rol WHERE u.id_usuario=? FOR UPDATE OF u",
            rs -> rs.next() ? new String[] {rs.getString(1), rs.getString(2), rs.getString(3)} : null, id);
        if (cuenta == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Trabajador no encontrado");
        if (cuenta[0].equals(actor.getName()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cambia tu propia contraseña desde Mi perfil");
        PoliticaClave.validar(request.clave(), cuenta[0], cuenta[2]);
        // Una cuenta compartida (Vitrina) no tiene dueño que pueda cambiarla: la contraseña asignada queda como definitiva.
        // Para los demás, la temporal vence a las PoliticaClave.HORAS_TEMPORAL horas si no la reemplazan.
        boolean debeCambiar = !PoliticaClave.esCuentaCompartida(cuenta[1]);
        jdbc.update("UPDATE usuario SET clave_hash=?, debe_cambiar_clave=?, clave_temporal_vence=?, " +
            "sesion_version=sesion_version+1, actualizado_en=CURRENT_TIMESTAMP WHERE id_usuario=?",
            encoder.encode(request.clave()), debeCambiar, debeCambiar ? PoliticaClave.venceTemporal() : null, id);
        jdbc.update("INSERT INTO bitacora_cambio(entidad, entidad_id, accion, datos_despues, actor) " +
            "VALUES ('usuario', ?, 'CLAVE', '{\"origen\": \"ADMINISTRACION\"}'::jsonb, ?)", id, actor.getName());
        return ResponseEntity.noContent().build();
    }

    /** Cambio de contraseña registrado en la bitácora: cuándo, quién lo hizo y cómo (nunca la contraseña). */
    public record EventoClave(java.time.OffsetDateTime fecha, String actor, String origen) {}

    /**
     * Historial de cambios de contraseña de un trabajador (los 10 más recientes) para la ficha.
     * Origen: ADMINISTRACION (restablecida), PERFIL (la cambió la persona) o RECUPERACION (código o solicitud).
     */
    @GetMapping("/{id}/clave/historial")
    public List<EventoClave> historialClave(@org.springframework.web.bind.annotation.PathVariable long id) {
        String usuario = jdbc.query("SELECT nombre_usuario FROM usuario WHERE id_usuario=?", rs -> rs.next() ? rs.getString(1) : null, id);
        if (usuario == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Trabajador no encontrado");
        return jdbc.query("SELECT registrado_en, actor, datos_despues->>'origen' FROM bitacora_cambio " +
            "WHERE entidad='usuario' AND entidad_id=? AND accion='CLAVE' ORDER BY id_cambio DESC LIMIT 10",
            (rs, n) -> new EventoClave(rs.getObject(1, java.time.OffsetDateTime.class), rs.getString(2),
                origenClave(rs.getString(3), rs.getString(2), usuario)), id);
    }

    /** Los registros anteriores a este historial no guardan el origen: se deduce del autor. */
    static String origenClave(String origen, String actor, String usuario) {
        if (origen != null) return origen;
        if (actor == null || actor.startsWith("recuperacion")) return "RECUPERACION";
        return actor.equals(usuario) ? "PERFIL" : "ADMINISTRACION";
    }

    @ExceptionHandler(DuplicateKeyException.class)
    public ResponseEntity<java.util.Map<String, String>> duplicado() {
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(java.util.Map.of("error", "El usuario o documento ya está registrado"));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<java.util.Map<String, Object>> datosInvalidos(MethodArgumentNotValidException ex) {
        java.util.List<String> campos = ex.getBindingResult().getFieldErrors().stream()
            .map(error -> error.getField()).distinct().sorted().toList();
        return ResponseEntity.badRequest().body(java.util.Map.of(
            "error", "Datos inválidos para crear la cuenta",
            "campos", campos));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<java.util.Map<String, String>> rolInvalido(ResponseStatusException ex) {
        return ResponseEntity.status(ex.getStatusCode())
            .body(java.util.Map.of("error", ex.getReason() == null ? "Solicitud inválida" : ex.getReason()));
    }
}
