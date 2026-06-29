package com.transportes.guias.service;

import com.transportes.guias.dto.GuiaRequest;
import com.transportes.guias.exception.RecursoNoEncontradoException;
import com.transportes.guias.model.EstadoGuia;
import com.transportes.guias.model.Guia;
import com.transportes.guias.repository.GuiaRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class GuiaService {

    private final GuiaRepository guiaRepository;
    private final PdfGuiaGenerator pdfGuiaGenerator;
    private final S3StorageService s3StorageService;

    public GuiaService(GuiaRepository guiaRepository,
                       PdfGuiaGenerator pdfGuiaGenerator,
                       S3StorageService s3StorageService) {
        this.guiaRepository = guiaRepository;
        this.pdfGuiaGenerator = pdfGuiaGenerator;
        this.s3StorageService = s3StorageService;
    }

    public Guia crear(GuiaRequest request) {
        Guia guia = new Guia();
        guia.setTransportista(request.getTransportista());
        guia.setOrigen(request.getOrigen());
        guia.setDestino(request.getDestino());
        guia.setDescripcionCarga(request.getDescripcionCarga());
        guia.setFechaDespacho(request.getFechaDespacho());
        guia.setEstado(EstadoGuia.CREADA);
        guia.setFechaCreacion(LocalDateTime.now());
        return guiaRepository.save(guia);
    }

    public Guia obtener(Long id) {
        return guiaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe la guia con id " + id));
    }

    /**
     * Genera el PDF de la guia y lo sube a S3, guardando la key resultante.
     */
    public Guia subirAS3(Long id) {
        Guia guia = obtener(id);
        byte[] pdf = pdfGuiaGenerator.generar(guia);
        String key = s3StorageService.subirGuia(guia.getId(), pdf);
        guia.setS3Key(key);
        guia.setEstado(EstadoGuia.SUBIDA_S3);
        guia.setFechaActualizacion(LocalDateTime.now());
        return guiaRepository.save(guia);
    }

    /**
     * Descarga el PDF de la guia. Si aun no se ha subido a S3, lo genera al vuelo.
     */
    public byte[] descargar(Long id) {
        Guia guia = obtener(id);
        if (guia.getS3Key() != null) {
            return s3StorageService.descargarGuia(guia.getS3Key());
        }
        return pdfGuiaGenerator.generar(guia);
    }

    public Guia actualizar(Long id, GuiaRequest request) {
        Guia guia = obtener(id);
        guia.setTransportista(request.getTransportista());
        guia.setOrigen(request.getOrigen());
        guia.setDestino(request.getDestino());
        guia.setDescripcionCarga(request.getDescripcionCarga());
        guia.setFechaDespacho(request.getFechaDespacho());
        guia.setFechaActualizacion(LocalDateTime.now());
        return guiaRepository.save(guia);
    }

    public void eliminar(Long id) {
        Guia guia = obtener(id);
        guiaRepository.delete(guia);
    }

    public List<Guia> consultar(String transportista, LocalDate fecha) {
        if (fecha != null) {
            return guiaRepository.findByTransportistaAndFechaDespacho(transportista, fecha);
        }
        return guiaRepository.findByTransportista(transportista);
    }
}
