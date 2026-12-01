package pe.indumotos.ventas.adapter.in.web;

import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.indumotos.ventas.application.port.in.EnsamblajeUseCase;

/** Adaptador de entrada (REST): Pedidos de ensamblaje y envío de reposiciones a Almacén. */
@RestController
@RequestMapping("/api/v1/ensamblaje")
public class EnsamblajeController {
    private final EnsamblajeUseCase servicio;

    public EnsamblajeController(EnsamblajeUseCase servicio) { this.servicio = servicio; }

    @GetMapping("/mecanicos")
    public List<String> mecanicos(Authentication a) { return servicio.mecanicos(a.getName()); }

    @GetMapping
    public List<EnsamblajeUseCase.Pedido> listar(Authentication a) { return servicio.listar(a.getName()); }

    @PostMapping
    public EnsamblajeUseCase.Pedido crear(@RequestBody EnsamblajeUseCase.Entrada e, Authentication a) {
        return servicio.crear(e, a.getName());
    }

    @PostMapping("/{id}/vista")
    public EnsamblajeUseCase.Pedido ver(@PathVariable long id, Authentication a) { return servicio.ver(id, a.getName()); }

    @GetMapping("/{id}/historial")
    public List<EnsamblajeUseCase.Evento> historial(@PathVariable long id, Authentication a) {
        return servicio.historial(id, a.getName());
    }

    @PostMapping("/{id}/avance")
    public void avanzar(@PathVariable long id, @RequestBody EnsamblajeUseCase.Cambio c, Authentication a) {
        servicio.avanzar(id, c, a.getName());
    }

    @PutMapping("/{id}")
    public EnsamblajeUseCase.Pedido editar(@PathVariable long id,@RequestBody EnsamblajeUseCase.Edicion cambio,Authentication a){return servicio.editar(id,cambio,a.getName());}
    @PostMapping("/{id}/anular")
    public EnsamblajeUseCase.Pedido anular(@PathVariable long id,@RequestBody EnsamblajeUseCase.Anulacion cambio,Authentication a){return servicio.anular(id,cambio,a.getName());}

    @GetMapping("/reposiciones")
    public List<EnsamblajeUseCase.Envio> envios(Authentication a) { return servicio.envios(a.getName()); }

    @PostMapping("/reposiciones/{id}/enviar")
    public void enviar(@PathVariable long id, Authentication a) { servicio.enviar(id, a.getName()); }
}
