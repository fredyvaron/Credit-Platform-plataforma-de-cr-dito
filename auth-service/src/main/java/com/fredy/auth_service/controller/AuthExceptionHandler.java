package com.fredy.auth_service.controller;

import org.springframework.beans.TypeMismatchException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatusCode;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.ErrorResponse;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestControllerAdvice
public class AuthExceptionHandler {

    private static final Logger UNEXPECTED_LOG = LoggerFactory.getLogger(AuthExceptionHandler.class);

    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<Map<String, String>> unauthorized() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("error", "Credenciales inválidas"));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<Map<String, String>> invalidRequest() {
        return ResponseEntity.badRequest()
                .body(Map.of("error", "Datos de entrada inválidos"));
    }

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<Map<String, String>> responseStatus(ResponseStatusException exception) {
        String reason = exception.getReason() == null ? "Error de negocio" : exception.getReason();
        return ResponseEntity.status(exception.getStatusCode())
                .body(Map.of("error", reason));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<Map<String, String>> dataConflict() {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("error", "El registro ya existe o viola una restricción"));
    }

    /**
     * Último recurso: los errores inesperados responden 500 con un mensaje fijo y el código de seguimiento,
     * sin stack trace ni detalles internos; el detalle queda en el log con el mismo código.
     * Las excepciones de seguridad se relanzan para que Spring Security responda 401/403, y las de Spring MVC
     * (JSON mal formado, método no permitido, ruta inexistente...) conservan su estado HTTP.
     */
    @ExceptionHandler(Exception.class)
    ResponseEntity<Map<String, String>> unexpected(Exception exception) throws Exception {
        if (exception instanceof AccessDeniedException || exception instanceof AuthenticationException) {
            throw exception;
        }
        if (exception instanceof HttpMessageNotReadableException
                || exception instanceof TypeMismatchException
                || exception instanceof BindException) {
            // Entrada inválida que Spring resuelve como 400 sin implementar ErrorResponse.
            return ResponseEntity.badRequest().body(Map.of("error", "Solicitud inválida"));
        }
        if (exception instanceof ErrorResponse errorResponse) {
            HttpStatusCode status = errorResponse.getStatusCode();
            String reason = exception instanceof ResponseStatusException statusException
                    ? statusException.getReason() : null;
            return ResponseEntity.status(status).body(Map.of("error", reason != null ? reason : clientErrorMessage(status)));
        }
        String correlationId = MDC.get("correlationId");
        UNEXPECTED_LOG.error("Error no controlado [correlationId={}]", correlationId, exception);
        String trackingCode = correlationId == null ? "no disponible" : correlationId;
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
                "error", "Error interno. Código de seguimiento: " + trackingCode,
                "correlationId", trackingCode));
    }

    private static String clientErrorMessage(HttpStatusCode status) {
        return switch (status.value()) {
            case 400 -> "Solicitud inválida";
            case 404 -> "Recurso no encontrado";
            case 405 -> "Método no permitido";
            case 406, 415 -> "Formato no soportado";
            default -> status.is5xxServerError() ? "Servicio no disponible" : "Solicitud no procesable";
        };
    }
}
