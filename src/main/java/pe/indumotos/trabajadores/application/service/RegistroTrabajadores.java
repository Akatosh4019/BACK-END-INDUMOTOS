package pe.indumotos.trabajadores.application.service;

import java.util.List;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.indumotos.seguridad.domain.PoliticaClave;
import pe.indumotos.shared.application.port.out.AuditoriaPort;
import pe.indumotos.shared.domain.ReglaNegocioException;
import pe.indumotos.trabajadores.application.port.in.RegistroTrabajadoresUseCase;
import pe.indumotos.trabajadores.application.port.in.SedesTrabajadorUseCase;
import pe.indumotos.trabajadores.application.port.out.TrabajadoresRepository;
import pe.indumotos.trabajadores.application.port.out.TrabajadoresRepository.Alta;
import pe.indumotos.trabajadores.application.port.out.TrabajadoresRepository.Filtro;
import pe.indumotos.trabajadores.domain.DatosTrabajador;
import pe.indumotos.trabajadores.domain.PoliticaSedes;
import pe.indumotos.trabajadores.domain.ReglasTrabajador;

@Service
public class RegistroTrabajadores implements RegistroTrabajadoresUseCase {
    private static final int TAMANO = 10;

    private final TrabajadoresRepository trabajadores;
    private final SedesTrabajadorUseCase sedes;
    private final AuditoriaPort auditoria;
    private final PasswordEncoder encoder;

    public RegistroTrabajadores(TrabajadoresRepository trabajadores, SedesTrabajadorUseCase sedes,
                                AuditoriaPort auditoria, PasswordEncoder encoder) {
        this.trabajadores = trabajadores;
        this.sedes = sedes;
        this.auditoria = auditoria;
        this.encoder = encoder;
    }

    @Override
    public Disponibilidad disponibilidad(String nombreUsuario) {
        String normalizado = nombreUsuario.trim().toLowerCase(java.util.Locale.ROOT);
        return new Disponibilidad(normalizado, !trabajadores.existeUsuario(normalizado));
    }

    @Override
    public List<RolAsignable> rolesAsignables() {
        return trabajadores.rolesActivos().stream().map(rol -> {
            var regla = PoliticaSedes.regla(rol.codigo());
            return new RolAsignable(rol.codigo(), rol.nombre(), rol.descripcion(),
                ReglasTrabajador.requiereTienda(rol.codigo()), regla.minimo(), regla.maximo(),
                PoliticaSedes.tipos(rol.codigo()), regla.alcanceGlobal());
        }).toList();
    }

    @Override
    public PaginaUsuarios listar(String buscar, String rol, String estado, long sede, int pagina, int tamano) {
        if (pagina < 0 || tamano != TAMANO)
            throw ReglaNegocioException.invalido("Página o tamaño no válidos");
        String filtro = buscar.trim();
        if (filtro.length() > 180)
            throw ReglaNegocioException.invalido("Búsqueda demasiado larga");
        String filtroRol = rol.trim().toUpperCase(Locale.ROOT);
        String filtroEstado = estado.trim().toUpperCase(Locale.ROOT);
        if (filtroRol.length() > 50 || (!filtroEstado.isEmpty()
            && !filtroEstado.equals("ACTIVO") && !filtroEstado.equals("INACTIVO")))
            throw ReglaNegocioException.invalido("Filtro no válido");
        var criterio = new Filtro(filtro, filtroRol, filtroEstado, sede);
        long total = trabajadores.contar(criterio);
        return new PaginaUsuarios(trabajadores.listar(criterio, tamano, (long) pagina * tamano), pagina, tamano, total);
    }

    @Override
    @Transactional
    public UsuarioCreado crear(NuevoTrabajador datos, String actor) {
        String rol = datos.rolCodigo().trim().toUpperCase(Locale.ROOT);
        Long rolId = trabajadores.idRolActivo(rol);
        if (rolId == null) throw ReglaNegocioException.invalido("Rol no válido o inactivo");
        // Sedes: lista nueva o, por compatibilidad, la tienda única de clientes anteriores.
        List<Long> sedesElegidas = datos.sedes() != null && !datos.sedes().isEmpty() ? datos.sedes()
            : datos.tiendaId() != null ? List.of(datos.tiendaId()) : List.of();
        if (sedesElegidas.isEmpty() && PoliticaSedes.regla(rol).minimo() > 0)
            throw ReglaNegocioException.invalido(
                PoliticaSedes.requiereTienda(rol) ? "Elige la tienda donde trabajará" : "Elige la sede donde trabaja");
        String usuario = datos.nombreUsuario().trim().toLowerCase(Locale.ROOT);
        var documento = DatosTrabajador.documento(datos.tipoDocumento(), datos.documento());
        String correo = DatosTrabajador.correo(datos.correo()); // opcional: la recuperación va por Administración
        PoliticaClave.validar(datos.clave(), usuario, datos.nombreCompleto());
        // La contraseña inicial la conoce Administración: el trabajador deberá cambiarla al ingresar
        // (salvo la cuenta compartida de Vitrina, cuya contraseña gestiona Administración).
        boolean debeCambiar = !PoliticaClave.esCuentaCompartida(rol);
        auditoria.registrarActor(actor);
        long id = trabajadores.crear(new Alta(rolId, datos.nombreCompleto().trim(), usuario, encoder.encode(datos.clave()),
            documento.tipo(), documento.numero(), DatosTrabajador.telefonoObligatorio(datos.telefono()), correo, actor,
            debeCambiar, debeCambiar ? PoliticaClave.venceTemporal() : null));
        sedes.guardar(id, sedesElegidas, datos.sedePrincipalId(), rol, actor);
        return new UsuarioCreado(id, datos.nombreCompleto().trim(), usuario, rol);
    }

    /**
     * Se cierran las sesiones del trabajador y deberá cambiarla al ingresar; queda en la bitácora sin guardar la clave.
     */
    @Override
    @Transactional
    public void restablecerClave(long id, String clave, String actor) {
        var cuenta = trabajadores.bloquearParaClave(id);
        if (cuenta == null) throw ReglaNegocioException.noEncontrado("Trabajador no encontrado");
        if (cuenta.nombreUsuario().equals(actor))
            throw ReglaNegocioException.conflicto("Cambia tu propia contraseña desde Mi perfil");
        PoliticaClave.validar(clave, cuenta.nombreUsuario(), cuenta.nombreCompleto());
        // Una cuenta compartida (Vitrina) no tiene dueño que pueda cambiarla: la contraseña asignada queda como definitiva.
        // Para los demás, la temporal vence a las PoliticaClave.HORAS_TEMPORAL horas si no la reemplazan.
        boolean debeCambiar = !PoliticaClave.esCuentaCompartida(cuenta.rolCodigo());
        trabajadores.asignarClaveTemporal(id, encoder.encode(clave), debeCambiar,
            debeCambiar ? PoliticaClave.venceTemporal() : null);
        trabajadores.registrarClaveDeAdministracion(id, actor);
    }

    @Override
    public FichaTrabajador ficha(long id) {
        var ficha = trabajadores.ficha(id);
        if (ficha == null) throw ReglaNegocioException.noEncontrado("Trabajador no encontrado");
        return ficha;
    }

    @Override
    @Transactional
    public FichaTrabajador actualizarDatos(long id, CambioDatos cambio, String actor) {
        auditoria.registrarActor(actor);
        String anterior = trabajadores.bloquearUsuario(id);
        if (anterior == null) throw ReglaNegocioException.noEncontrado("Trabajador no encontrado");
        String usuario = cambio.nombreUsuario().trim().toLowerCase(Locale.ROOT);
        var documento = DatosTrabajador.documento(cambio.tipoDocumento(), cambio.documento());
        String correo = DatosTrabajador.correo(cambio.correo());
        trabajadores.actualizarDatos(id, cambio.nombreCompleto().trim(), usuario, documento.tipo(), documento.numero(),
            DatosTrabajador.telefonoObligatorio(cambio.telefono()), correo, !anterior.equals(usuario));
        return ficha(id);
    }

    /** Origen: ADMINISTRACION (restablecida), PERFIL (la cambió la persona) o RECUPERACION. */
    @Override
    public List<EventoClave> historialClave(long id) {
        String usuario = trabajadores.nombreUsuario(id);
        if (usuario == null) throw ReglaNegocioException.noEncontrado("Trabajador no encontrado");
        return trabajadores.cambiosDeClave(id, 10).stream().map(c -> new EventoClave(c.fecha(), c.actor(),
            ReglasTrabajador.origenClave(c.origen(), c.actor(), usuario))).toList();
    }
}
