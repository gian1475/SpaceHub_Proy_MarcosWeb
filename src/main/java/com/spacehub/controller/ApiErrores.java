package com.spacehub.controller;

import java.util.Map;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

/** Convierte los errores de la API en respuestas JSON con la forma {"mensaje": "..."}. */
@RestControllerAdvice(
    assignableTypes = {
        ReservaApiController.class,
        AuthApiController.class,
        CatalogoApiController.class,
    }
)
public class ApiErrores {

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<Map<String, String>> jsonInvalido() {
        return responder(
            HttpStatus.BAD_REQUEST,
            "El JSON o el formato de fecha y hora no es válido."
        );
    }

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<Map<String, String>> estado(ResponseStatusException ex) {
        return responder(
            ex.getStatusCode(),
            "El recurso o los parámetros solicitados no son válidos."
        );
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<Map<String, String>> datos() {
        return responder(
            HttpStatus.BAD_REQUEST,
            "Datos inválidos. Revisa el espacio, fecha, horario y disponibilidad."
        );
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<Map<String, String>> validacion() {
        return responder(HttpStatus.BAD_REQUEST, "Revisa los campos enviados.");
    }

    @ExceptionHandler(ConcurrencyFailureException.class)
    ResponseEntity<Map<String, String>> conflicto() {
        return responder(
            HttpStatus.CONFLICT,
            "El espacio está siendo modificado. Intenta de nuevo."
        );
    }

    private static ResponseEntity<Map<String, String>> responder(
        HttpStatusCode status,
        String mensaje
    ) {
        return ResponseEntity.status(status)
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.of("mensaje", mensaje));
    }
}
