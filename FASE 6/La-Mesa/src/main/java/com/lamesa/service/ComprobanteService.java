package com.lamesa.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.lamesa.dto.ComprobanteReserva;
import com.lamesa.exception.RecursoNoEncontradoException;
import com.lamesa.repository.ReservaRepository;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Comprobante 08B y QR del titular (B13). La identidad procede de la sesión y la lectura reutiliza
 * ReservaRepository.buscarPropia; el QR se genera en memoria con ZXing y no se persiste.
 */
@Service
@Profile("mysql")
@PreAuthorize("hasRole('CLIENTE') and hasAuthority('GESTIONAR_RESERVAS_PROPIAS')")
@Transactional(readOnly = true)
public class ComprobanteService {
    private static final int TAMANO_QR = 280;
    private final ReservaRepository reservas;

    public ComprobanteService(ReservaRepository reservas) {
        this.reservas = reservas;
    }

    public ComprobanteReserva obtenerPropio(long idReserva) {
        if (idReserva <= 0 || idReserva > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Identificador de reserva inválido.");
        }
        return reservas.buscarPropia(idReserva, AuthService.identidad())
            .map(ComprobanteReserva::de)
            .orElseThrow(RecursoNoEncontradoException::new);
    }

    /** Vuelve a comprobar el titular aunque la página HTML ya se haya autorizado. */
    public byte[] generarQrPropio(long idReserva) {
        return qrPng(obtenerPropio(idReserva).codigoUnico());
    }

    static byte[] qrPng(String contenido) {
        try {
            var matriz = new QRCodeWriter().encode(contenido, BarcodeFormat.QR_CODE, TAMANO_QR, TAMANO_QR, Map.of(
                EncodeHintType.CHARACTER_SET, StandardCharsets.UTF_8.name(),
                EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M,
                EncodeHintType.MARGIN, 2));
            var salida = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matriz, "PNG", salida);
            return salida.toByteArray();
        } catch (WriterException error) {
            throw new IllegalStateException("No se pudo generar el código QR.", error);
        } catch (IOException error) {
            throw new UncheckedIOException("No se pudo escribir el código QR.", error);
        }
    }
}
