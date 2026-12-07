package nest.com.budget_app.handlers;

import jakarta.validation.ConstraintViolationException;
import jakarta.validation.UnexpectedTypeException;
import nest.com.budget_app.dtos.FieldErrorItem;
import nest.com.budget_app.dtos.ValidationApiError;
import nest.com.budget_app.exceptions.*;
import nest.com.budget_app.utils.StringUtils;
import org.springframework.boot.json.JsonParseException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import tools.jackson.databind.exc.InvalidFormatException;
import tools.jackson.databind.exc.UnrecognizedPropertyException;

@RestControllerAdvice
public class GlobalExceptionHandler {

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ValidationApiError> handleValidation(MethodArgumentNotValidException ex) {
    var errors =
        ex.getBindingResult().getFieldErrors().stream()
            .map(e ->
                new FieldErrorItem(StringUtils.toSnakeCase(e.getField()), e.getDefaultMessage()))
            .toList();
    return ResponseEntity.badRequest().body(new ValidationApiError(errors));
  }

  @ExceptionHandler(DataIntegrityViolationException.class)
  public ResponseEntity<ApiError> handleConflict(DataIntegrityViolationException ex) {
    return ResponseEntity.status(HttpStatus.CONFLICT)
        .body(new ApiError("This record already exists."));
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ResponseEntity<ApiError> handleUnreadableBody(HttpMessageNotReadableException ex) {
    Throwable cause = ex.getMostSpecificCause();
    String message = "Malformed or invalid request body.";
    if (cause instanceof UnrecognizedPropertyException upe) {
      message = String.format("Unrecognized field '%s'", upe.getPropertyName());
    } else if (cause instanceof JsonParseException) {
      message = "Invalid JSON syntax.";
    } else if (cause instanceof InvalidFormatException ife) {
      message =
          String.format(
              "Invalid value '%s' for field '%s'.",
              ife.getValue(),
              ife.getPath().isEmpty() ? "unknown" : ife.getPath().getLast().getPropertyName());
    }
    return ResponseEntity.badRequest().body(new ApiError(message));
  }

  @ExceptionHandler({HandlerMethodValidationException.class, ConstraintViolationException.class})
  public ResponseEntity<ApiError> handleParams(Exception ex) {
    return ResponseEntity.badRequest().body(new ApiError("Invalid request parameter."));
  }

  @ExceptionHandler(MethodArgumentTypeMismatchException.class)
  public ResponseEntity<ApiError> handleParams(MethodArgumentTypeMismatchException ex) {
    return ResponseEntity.badRequest()
        .body(new ApiError(String.format("Invalid path value: '%s'", ex.getValue().toString())));
  }

  @ExceptionHandler(UnexpectedTypeException.class)
  public ResponseEntity<ApiError> handleUnexpectedType(UnexpectedTypeException ex) {
    return ResponseEntity.badRequest().body(new ApiError("Invalid type: " + ex));
  }

  @ExceptionHandler(UnprocessableException.class)
  public ResponseEntity<ApiError> handleUnprocessable(UnprocessableException ex) {
    return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
        .body(new ApiError(ex.getMessage()));
  }

  @ExceptionHandler(NotFoundException.class)
  public ResponseEntity<ApiError> handleNotFound(NotFoundException ex) {
    return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ApiError(ex.getMessage()));
  }

  @ExceptionHandler(UnauthorizedException.class)
  public ResponseEntity<ApiError> handleUnauthorized(UnauthorizedException ex) {
    return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new ApiError(ex.getMessage()));
  }

  @ExceptionHandler(UnsupportedActionException.class)
  public ResponseEntity<ApiError> handleUnsupportedAction(UnsupportedActionException ex) {
    return ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiError(ex.getMessage()));
  }
}
