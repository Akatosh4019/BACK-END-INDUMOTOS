package pe.indumotos.inventario.application.service;

import pe.indumotos.inventario.application.port.in.EditarMotocicletaUseCase;
import pe.indumotos.inventario.application.port.in.RegistrarMotocicletaUseCase;
import pe.indumotos.inventario.application.port.in.DiferenciasUseCase;
import pe.indumotos.inventario.application.port.out.DiferenciasRepository;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.indumotos.inventario.domain.Motocicleta;
import pe.indumotos.inventario.application.port.out.MotocicletaRepository;
import pe.indumotos.shared.domain.ReglaNegocioException;

@Service
public class DiferenciasService implements DiferenciasUseCase {
    private static final Set<String> CAMPOS = Set.of(
            "marca", "modelo", "color", "chasisCompleto", "numeroMotor", "dua", "itemDua");

    private final DiferenciasRepository casos;
    private final MotocicletaRepository motos;
    private final EditarMotocicletaUseCase editor;

    public DiferenciasService(DiferenciasRepository casos, MotocicletaRepository motos,
            EditarMotocicletaUseCase editor) {
        this.casos = casos;
        this.motos = motos;
        this.editor = editor;
    }

    @Override
    public Pagina listar(String actor, String estado, int pagina) {
        if (pagina < 0 || !Set.of("PENDIENTE", "RESUELTA", "TODAS").contains(estado))
            throw ReglaNegocioException.invalido("Filtro o página no válidos");
        boolean inventarios = puedeVerTodos(actor);
        long total = casos.contar(estado, inventarios, actor);
        var items = casos.listar(estado, inventarios, actor, 10, (long) pagina * 10);
        return new Pagina(items, pagina, total);
    }

    @Override
    @Transactional
    public void reportar(long motoId, String campo, String observado, String descripcion,
            String actor) {
        if (!CAMPOS.contains(campo) || !texto(observado, 300) || !texto(descripcion, 1000))
            throw ReglaNegocioException.invalido("Completa el campo y la diferencia observada");
        if (!casos.existeMoto(motoId))
            throw ReglaNegocioException.noEncontrado("Moto no encontrada");
        casos.reportar(motoId, campo, observado.trim(), descripcion.trim(), actor);
    }

    @Override
    @Transactional
    public void resolver(long casoId, String corregido, String fuente, String resolucion,
            String actor) {
        if (!texto(corregido, 300) || !texto(fuente, 500) || !texto(resolucion, 1000))
            throw ReglaNegocioException.invalido("Indica valor, fuente y resolución");

        var caso = casos.bloquearPendiente(casoId)
                .orElseThrow(() -> ReglaNegocioException.conflicto(
                        "Caso inexistente o ya resuelto"));
        long motoId = caso.motocicletaId();
        String campo = caso.campo();

        casos.bloquearMoto(motoId);
        Motocicleta anterior = motos.buscarPorId(motoId);
        String previo = valor(anterior, campo);
        String nuevo = corregido.trim();
        try {
            editor.ejecutar(
                    motoId,
                    valorPara("marca", campo, nuevo, anterior.marca()),
                    valorPara("modelo", campo, nuevo, anterior.modelo()),
                    valorPara("color", campo, nuevo, anterior.color()),
                    valorPara("chasisCompleto", campo, nuevo, anterior.chasisCompleto()),
                    valorPara("numeroMotor", campo, nuevo, anterior.numeroMotor()),
                    valorPara("dua", campo, nuevo, anterior.dua()),
                    valorPara("itemDua", campo, nuevo, anterior.itemDua()));
        } catch (RegistrarMotocicletaUseCase.DatosInvalidos ex) {
            throw ReglaNegocioException.invalido(
                    "El valor corregido no es válido para la ficha o el catálogo");
        } catch (RegistrarMotocicletaUseCase.ChasisDuplicado ex) {
            throw ReglaNegocioException.conflicto("El chasis corregido ya pertenece a otra moto");
        }
        casos.resolver(casoId, previo, nuevo, fuente.trim(), resolucion.trim(), actor);
    }

    private boolean puedeVerTodos(String actor) {
        String rol = casos.rolDe(actor);
        return Set.of("ADMIN", "INVENTARIOS").contains(rol);
    }

    private String valor(Motocicleta m, String campo) {
        return switch (campo) {
            case "marca" -> m.marca();
            case "modelo" -> m.modelo();
            case "color" -> m.color();
            case "chasisCompleto" -> m.chasisCompleto();
            case "numeroMotor" -> m.numeroMotor();
            case "dua" -> m.dua();
            default -> m.itemDua();
        };
    }

    private String valorPara(String nombre, String campo, String nuevo, String actual) {
        return nombre.equals(campo) ? nuevo : actual;
    }

    private boolean texto(String valor, int max) {
        return valor != null && !valor.isBlank() && valor.trim().length() <= max;
    }
}
