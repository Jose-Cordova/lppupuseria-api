package com.devjose.lppupuseria_api.exceptions;

import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Manejador global de errores de la API.
 * Todas las respuestas de error usan ProblemDetail (RFC 9457),
 * con los errores de validación por campo en la propiedad "errors".
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    // --- Errores de validación ---

    // Validación de @RequestBody con @Valid (@NotBlank, @Size, etc.)
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleValidationError(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(err ->
                errors.put(err.getField(), err.getDefaultMessage()));
        ex.getBindingResult().getGlobalErrors().forEach(err ->
                errors.put(err.getObjectName(), err.getDefaultMessage()));

        ProblemDetail problem = buildProblem(
                HttpStatus.BAD_REQUEST,
                "Error de validación",
                "Error de validación en los campos enviados.");
        problem.setProperty("errors", errors);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(problem);
    }

    // Validación de parámetros sueltos (@PathVariable, @RequestParam) con @Validated
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ProblemDetail> handleConstraintViolation(ConstraintViolationException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getConstraintViolations().forEach(violation ->
                errors.put(violation.getPropertyPath().toString(), violation.getMessage()));

        ProblemDetail problem = buildProblem(
                HttpStatus.BAD_REQUEST,
                "Error de validación",
                "Error de validación en los parámetros enviados.");
        problem.setProperty("errors", errors);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(problem);
    }

    // Validación de parámetros de métodos del controlador (Spring 6.1+)
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ProblemDetail> handleHandlerMethodValidation(HandlerMethodValidationException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getParameterValidationResults().forEach(result -> {
            String paramName = result.getMethodParameter().getParameterName();
            result.getResolvableErrors().forEach(err ->
                    errors.putIfAbsent(paramName != null ? paramName : "parametro", err.getDefaultMessage()));
        });
        ex.getCrossParameterValidationResults().forEach(err ->
                errors.putIfAbsent("parametros", err.getDefaultMessage()));

        ProblemDetail problem = buildProblem(
                HttpStatus.BAD_REQUEST,
                "Error de validación",
                "Error de validación en los parámetros enviados.");
        problem.setProperty("errors", errors);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(problem);
    }

    // --- Errores de petición mal formada ---

    // JSON mal formado o tipo de dato incorrecto en el cuerpo
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ProblemDetail> handleNotReadable(HttpMessageNotReadableException ex) {
        return buildResponse(
                HttpStatus.BAD_REQUEST,
                "Solicitud inválida",
                "El cuerpo de la petición no es válido o está mal formado.");
    }

    // Tipo incorrecto en un parámetro (ej. id no numérico en la ruta)
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ProblemDetail> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        String expected = ex.getRequiredType() != null ? ex.getRequiredType().getSimpleName() : "válido";
        return buildResponse(
                HttpStatus.BAD_REQUEST,
                "Solicitud inválida",
                "El parámetro '" + ex.getName() + "' tiene un tipo inválido. Se esperaba: " + expected + ".");
    }

    // Falta un parámetro requerido de la petición
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ProblemDetail> handleMissingParameter(MissingServletRequestParameterException ex) {
        return buildResponse(
                HttpStatus.BAD_REQUEST,
                "Solicitud inválida",
                "Falta el parámetro requerido '" + ex.getParameterName() + "'.");
    }

    // Método HTTP no soportado para la ruta
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ProblemDetail> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex) {
        return buildResponse(
                HttpStatus.METHOD_NOT_ALLOWED,
                "Método no permitido",
                "El método HTTP '" + ex.getMethod() + "' no está soportado para esta ruta.");
    }

    // Imagen (u otro archivo) que supera el limite configurado en la subida multipart
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ProblemDetail> handleMaxUploadSize(MaxUploadSizeExceededException ex) {
        return buildResponse(
                HttpStatus.BAD_REQUEST,
                "Solicitud inválida",
                "La imagen supera el tamaño máximo permitido de 5 MB.");
    }

    // Falta una parte obligatoria del formulario multipart (ej. "dto")
    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<ProblemDetail> handleMissingPart(MissingServletRequestPartException ex) {
        return buildResponse(
                HttpStatus.BAD_REQUEST,
                "Solicitud inválida",
                "Falta la parte requerida '" + ex.getRequestPartName() + "' en la petición.");
    }

    // --- Errores de negocio ---

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleResourceNotFound(ResourceNotFoundException ex) {
        return buildResponse(HttpStatus.NOT_FOUND, "Recurso no encontrado", ex.getMessage());
    }

    // Ruta inexistente
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ProblemDetail> handleNoResourceFound(NoResourceFoundException ex) {
        return buildResponse(
                HttpStatus.NOT_FOUND,
                "Recurso no encontrado",
                "La ruta solicitada no existe.");
    }

    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<ProblemDetail> handleBadRequest(BadRequestException ex) {
        return buildResponse(HttpStatus.BAD_REQUEST, "Solicitud inválida", ex.getMessage());
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ProblemDetail> handleConflict(ConflictException ex) {
        return buildResponse(HttpStatus.CONFLICT, "Conflicto", ex.getMessage());
    }

    @ExceptionHandler(ForbiddenException.class)
    public ResponseEntity<ProblemDetail> handleForbidden(ForbiddenException ex) {
        return buildResponse(HttpStatus.FORBIDDEN, "Acceso denegado", ex.getMessage());
    }

    // Credenciales invalidas o usuario inactivo en el login -> 401
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ProblemDetail> handleAuthentication(AuthenticationException ex) {
        return buildResponse(
                HttpStatus.UNAUTHORIZED,
                "No autenticado",
                "Credenciales inválidas o usuario inactivo.");
    }

    // --- Errores de base de datos ---

    // Conflicto de concurrencia optimista (@Version) -> 409
    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<ProblemDetail> handleOptimisticLock(OptimisticLockingFailureException ex) {
        log.warn("Conflicto de concurrencia optimista: {}", ex.getMessage());
        return buildResponse(
                HttpStatus.CONFLICT,
                "Conflicto de concurrencia",
                "El recurso fue modificado por otra operación. Recarga los datos e intenta de nuevo.");
    }

    // Violación de restricciones de integridad (unique, FK, check) -> 409
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ProblemDetail> handleDataIntegrity(DataIntegrityViolationException ex) {
        log.warn("Violación de integridad de datos: {}", ex.getMostSpecificCause().getMessage());
        return buildResponse(
                HttpStatus.CONFLICT,
                "Conflicto de datos",
                "La operación entra en conflicto con datos existentes o relacionados.");
    }

    // Cualquier otro error de acceso a datos -> 500 sin exponer detalles internos
    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ProblemDetail> handleDbError(DataAccessException ex) {
        log.error("Error de acceso a datos", ex);
        return buildResponse(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Error interno",
                "Error al realizar la operación en la base de datos.");
    }

    // Denegación de acceso lanzada por seguridad a nivel de método
    // (los filtros de seguridad usan RestSecurityErrorHandler)
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ProblemDetail> handleAccessDenied(AccessDeniedException ex) {
        return buildResponse(
                HttpStatus.FORBIDDEN,
                "Acceso denegado",
                "No tienes permisos para realizar esta acción.");
    }

    // --- Errores no controlados ---

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpected(Exception ex) {
        log.error("Error no controlado", ex);
        return buildResponse(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Error interno",
                "Ocurrió un error inesperado en el servidor.");
    }

    // --- Helpers ---

    private ResponseEntity<ProblemDetail> buildResponse(HttpStatus status, String title, String detail) {
        return ResponseEntity.status(status).body(buildProblem(status, title, detail));
    }

    private ProblemDetail buildProblem(HttpStatus status, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        return problem;
    }
}
