package com.spacehub.controller;

import com.spacehub.service.ErrorAplicacion;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

@ControllerAdvice
public class ErroresAplicacion {

    @ExceptionHandler(ErrorAplicacion.class)
    public ResponseEntity<Map<String, String>> manejar(
        ErrorAplicacion error,
        HttpServletRequest request,
        HttpServletResponse response
    ) throws IOException {
        int estado = switch (error.getTipo()) {
            case DATOS_INVALIDOS -> 400;
            case NO_ENCONTRADO -> 404;
            case SIN_PERMISO -> 403;
        };
        String ruta = request.getRequestURI().substring(request.getContextPath().length());
        if (ruta.startsWith("/api/")) {
            return ResponseEntity.status(estado)
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .body(Map.of("mensaje", error.getMessage()));
        }
        response.sendError(estado);
        return null;
    }
}
