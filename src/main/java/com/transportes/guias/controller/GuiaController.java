package com.transportes.guias.controller;

import com.transportes.guias.dto.GuiaRequest;
import com.transportes.guias.dto.GuiaResponse;
import com.transportes.guias.model.Guia;
import com.transportes.guias.service.GuiaService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/guias")
public class GuiaController {

    private final GuiaService guiaService;

    public GuiaController(GuiaService guiaService) {
        this.guiaService = guiaService;
    }

    // 1. Crear guias de despacho. (rol gestor)
    @PostMapping
    public ResponseEntity<GuiaResponse> crear(@Valid @RequestBody GuiaRequest request) {
        Guia guia = guiaService.crear(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(GuiaResponse.fromEntity(guia));
    }

    // 2. Subir guias generadas a S3. (rol gestor)
    @PostMapping("/{id}/subir")
    public ResponseEntity<GuiaResponse> subirAS3(@PathVariable Long id) {
        Guia guia = guiaService.subirAS3(id);
        return ResponseEntity.ok(GuiaResponse.fromEntity(guia));
    }

    // 3. Descargar guias con validacion de permisos. (SOLO rol descargas)
    @GetMapping("/{id}/descargar")
    public ResponseEntity<byte[]> descargar(@PathVariable Long id) {
        byte[] contenido = guiaService.descargar(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=guia-" + id + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(contenido);
    }

    // 4. Modificar o actualizar guias. (rol gestor)
    @PutMapping("/{id}")
    public ResponseEntity<GuiaResponse> actualizar(@PathVariable Long id,
                                                   @Valid @RequestBody GuiaRequest request) {
        Guia guia = guiaService.actualizar(id, request);
        return ResponseEntity.ok(GuiaResponse.fromEntity(guia));
    }

    // 5. Eliminar guias especificas. (rol gestor)
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        guiaService.eliminar(id);
        return ResponseEntity.noContent().build();
    }

    // 6. Consultar guias por transportista y fecha. (rol gestor)
    @GetMapping
    public ResponseEntity<List<GuiaResponse>> consultar(
            @RequestParam String transportista,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
        List<GuiaResponse> guias = guiaService.consultar(transportista, fecha).stream()
                .map(GuiaResponse::fromEntity)
                .toList();
        return ResponseEntity.ok(guias);
    }
}
