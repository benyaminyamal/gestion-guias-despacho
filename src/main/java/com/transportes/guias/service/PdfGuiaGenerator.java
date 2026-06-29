package com.transportes.guias.service;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfWriter;
import com.transportes.guias.model.Guia;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.format.DateTimeFormatter;

/**
 * Genera el documento PDF de una guia de despacho usando OpenPDF.
 */
@Component
public class PdfGuiaGenerator {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd-MM-yyyy");

    public byte[] generar(Guia guia) {
        Document document = new Document();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PdfWriter.getInstance(document, out);
        document.open();

        Font titulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 20, Color.DARK_GRAY);
        Font subtitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12, Color.BLACK);
        Font normal = FontFactory.getFont(FontFactory.HELVETICA, 12, Color.BLACK);

        Paragraph header = new Paragraph("GUIA DE DESPACHO", titulo);
        header.setAlignment(Element.ALIGN_CENTER);
        header.setSpacingAfter(20);
        document.add(header);

        document.add(linea("N\u00ba de Guia:", String.valueOf(guia.getId()), subtitulo, normal));
        document.add(linea("Transportista:", guia.getTransportista(), subtitulo, normal));
        document.add(linea("Origen:", guia.getOrigen(), subtitulo, normal));
        document.add(linea("Destino:", guia.getDestino(), subtitulo, normal));
        document.add(linea("Fecha de Despacho:", guia.getFechaDespacho().format(FECHA), subtitulo, normal));
        document.add(linea("Estado:", guia.getEstado().name(), subtitulo, normal));

        Paragraph cargaTitulo = new Paragraph("Descripcion de la carga:", subtitulo);
        cargaTitulo.setSpacingBefore(15);
        document.add(cargaTitulo);
        document.add(new Paragraph(guia.getDescripcionCarga(), normal));

        document.close();
        return out.toByteArray();
    }

    private Paragraph linea(String etiqueta, String valor, Font fontEtiqueta, Font fontValor) {
        Paragraph p = new Paragraph();
        p.add(new com.lowagie.text.Chunk(etiqueta + " ", fontEtiqueta));
        p.add(new com.lowagie.text.Chunk(valor == null ? "" : valor, fontValor));
        p.setSpacingAfter(6);
        return p;
    }
}
