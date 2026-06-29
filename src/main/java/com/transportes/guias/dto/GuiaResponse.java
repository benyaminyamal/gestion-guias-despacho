package com.transportes.guias.dto;

import com.transportes.guias.model.EstadoGuia;
import com.transportes.guias.model.Guia;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class GuiaResponse {

    private Long id;
    private String transportista;
    private String origen;
    private String destino;
    private String descripcionCarga;
    private LocalDate fechaDespacho;
    private EstadoGuia estado;
    private String s3Key;
    private LocalDateTime fechaCreacion;
    private LocalDateTime fechaActualizacion;

    public static GuiaResponse fromEntity(Guia guia) {
        GuiaResponse r = new GuiaResponse();
        r.id = guia.getId();
        r.transportista = guia.getTransportista();
        r.origen = guia.getOrigen();
        r.destino = guia.getDestino();
        r.descripcionCarga = guia.getDescripcionCarga();
        r.fechaDespacho = guia.getFechaDespacho();
        r.estado = guia.getEstado();
        r.s3Key = guia.getS3Key();
        r.fechaCreacion = guia.getFechaCreacion();
        r.fechaActualizacion = guia.getFechaActualizacion();
        return r;
    }

    public Long getId() {
        return id;
    }

    public String getTransportista() {
        return transportista;
    }

    public String getOrigen() {
        return origen;
    }

    public String getDestino() {
        return destino;
    }

    public String getDescripcionCarga() {
        return descripcionCarga;
    }

    public LocalDate getFechaDespacho() {
        return fechaDespacho;
    }

    public EstadoGuia getEstado() {
        return estado;
    }

    public String getS3Key() {
        return s3Key;
    }

    public LocalDateTime getFechaCreacion() {
        return fechaCreacion;
    }

    public LocalDateTime getFechaActualizacion() {
        return fechaActualizacion;
    }
}
