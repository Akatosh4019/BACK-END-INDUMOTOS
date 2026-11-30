package pe.indumotos.ventas.adapter.in.web;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import pe.indumotos.shared.domain.ReglaNegocioException;
import pe.indumotos.ventas.application.port.in.AdjuntosVentaUseCase;
import pe.indumotos.ventas.application.port.in.RegistroVentasUseCase;

/** Adaptador de entrada (REST): Registro de ventas, con o sin comprobantes adjuntos. */
@RestController
@RequestMapping("/api/v1/comercial/ventas")
public class RegistroVentasController {
    private final RegistroVentasUseCase servicio;
    private final AdjuntosVentaUseCase adjuntos;

    public RegistroVentasController(RegistroVentasUseCase servicio, AdjuntosVentaUseCase adjuntos) {
        this.servicio = servicio;
        this.adjuntos = adjuntos;
    }

    @GetMapping
    public RegistroVentasUseCase.Pagina listar(@RequestParam(defaultValue = "") String buscar, @RequestParam(defaultValue = "") String desde,
                                               @RequestParam(defaultValue = "") String hasta, @RequestParam(defaultValue = "0") int pagina,
                                               Authentication a) {
        return servicio.listar(buscar, desde, hasta, pagina, a.getName());
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RegistroVentasUseCase.Registro> crear(@RequestBody RegistroVentasUseCase.Entrada e, Authentication a) {
        return ResponseEntity.status(201).body(servicio.guardar(null, e, a.getName()));
    }

    @PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public RegistroVentasUseCase.Registro editar(@PathVariable long id, @RequestBody RegistroVentasUseCase.Entrada e, Authentication a) {
        return servicio.guardar(id, e, a.getName());
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<RegistroVentasUseCase.Registro> crearConArchivos(@RequestPart RegistroVentasUseCase.Entrada entrada,
                                                                           @RequestPart(required = false) List<Long> conservar,
                                                                           @RequestPart(required = false) List<MultipartFile> archivos,
                                                                           Authentication a) {
        return ResponseEntity.status(201).body(adjuntos.guardar(null, entrada, conservar, convertir(archivos), a.getName()));
    }

    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public RegistroVentasUseCase.Registro editarConArchivos(@PathVariable long id, @RequestPart RegistroVentasUseCase.Entrada entrada,
                                                            @RequestPart(required = false) List<Long> conservar,
                                                            @RequestPart(required = false) List<MultipartFile> archivos,
                                                            Authentication a) {
        return adjuntos.guardar(id, entrada, conservar, convertir(archivos), a.getName());
    }

    @GetMapping("/{id}/adjuntos")
    public List<AdjuntosVentaUseCase.Adjunto> listarAdjuntos(@PathVariable long id, Authentication a) {
        return adjuntos.listar(id, a.getName());
    }

    /** Descarga como archivo adjunto (nunca se muestra dentro de la página). */
    @GetMapping("/{id}/adjuntos/{adjunto}")
    public ResponseEntity<byte[]> archivo(@PathVariable long id, @PathVariable long adjunto, Authentication a) {
        var f = adjuntos.descargar(id, adjunto, a.getName());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).header("X-Content-Type-Options", "nosniff")
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(f.nombre(), StandardCharsets.UTF_8).build().toString())
            .contentType(MediaType.parseMediaType(f.tipo())).body(f.contenido());
    }

    private static List<AdjuntosVentaUseCase.ArchivoRecibido> convertir(List<MultipartFile> archivos) {
        if (archivos == null) return List.of();
        if (archivos.size() > AdjuntosVentaUseCase.MAXIMO)
            throw ReglaNegocioException.invalido("Puedes adjuntar como máximo 4 archivos.");
        return archivos.stream().map(archivo -> {
            if (archivo.isEmpty() || archivo.getSize() > AdjuntosVentaUseCase.TAMANO_MAXIMO)
                throw ReglaNegocioException.invalido("Cada archivo debe pesar hasta 5 MB.");
            try {
                return new AdjuntosVentaUseCase.ArchivoRecibido(archivo.getOriginalFilename(), archivo.getContentType(), archivo.getBytes());
            } catch (IOException e) {
                throw ReglaNegocioException.invalido("No se pudo leer el comprobante.");
            }
        }).toList();
    }
}
