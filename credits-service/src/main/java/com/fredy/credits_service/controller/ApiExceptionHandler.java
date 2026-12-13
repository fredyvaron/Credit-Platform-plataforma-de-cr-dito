package com.fredy.credits_service.controller;

import org.springframework.beans.TypeMismatchException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatusCode;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.ErrorResponse;
import com.fredy.credits_service.exception.RemoteServiceException;
import com.fredy.credits_service.exception.ResourceNotFoundException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger UNEXPECTED_LOG = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<Map<String, Object>> invalidRequest(MethodArgumentNotValidException exception) {
        Map<String, String> fields = new LinkedHashMap<>();
        exception.getBindingResult().getFieldErrors()
                .forEach(error -> fields.putIfAbsent(error.getField(), error.getDefaultMessage()));
        return ResponseEntity.badRequest().body(Map.of(
                "error", "Datos de entrada inválidos",
                "fields", fields));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<Map<String, String>> invalidArgument(IllegalArgumentException exception) {
        return ResponseEntity.badRequest().body(Map.of("error", exception.getMessage()));
    }

    @ExceptionHandler(IllegalStateException.class)
    ResponseEntity<Map<String, String>> invalidState(IllegalStateException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", exception.getMessage()));
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    ResponseEntity<Map<String, String>> notFound(ResourceNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of(
                "code", "RESOURCE_NOT_FOUND",
                "error", exception.getMessage()));
    }

    @ExceptionHandler(RemoteServiceException.class)
    ResponseEntity<Map<String, String>> remoteService(RemoteServiceException exception) {
        return ResponseEntity.status(exception.getStatus())
                .body(Map.of("error", exception.getMessage()));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<Map<String, String>> dataConflict() {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("error", "El registro ya existe o viola una restricción"));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<Map<String, String>> uploadTooLarge() {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
                .body(Map.of("error", "El archivo supera el límite de 5 MB"));
    }

    /** Devuelve el motivo (p. ej. "pertenece a otra oficina"); el manejador por defecto lo ocultaba. */
    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<Map<String, String>> statusException(ResponseStatusException exception) {
        String reason = exception.getReason() == null ? "Operación no permitida" : exception.getReason();
        return ResponseEntity.status(exception.getStatusCode()).body(Map.of("error", reason));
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
