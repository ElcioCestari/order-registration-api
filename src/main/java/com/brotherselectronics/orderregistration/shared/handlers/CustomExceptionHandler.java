package com.brotherselectronics.orderregistration.shared.handlers;

import com.brotherselectronics.orderregistration.shared.exceptions.BadRequestException;
import com.brotherselectronics.orderregistration.shared.exceptions.ConflictException;
import com.brotherselectronics.orderregistration.shared.exceptions.NotFoundException;
import com.brotherselectronics.orderregistration.shared.exceptions.KeyAlreadyExistsException;
import com.brotherselectronics.orderregistration.shared.exceptions.UnprocessableEntityException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import jakarta.validation.ConstraintDeclarationException;
import jakarta.validation.ConstraintViolationException;

import static java.time.LocalDateTime.now;
import static org.springframework.http.HttpStatus.*;

@Slf4j
@ControllerAdvice
public class CustomExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(value = Exception.class)
    @ResponseStatus(INTERNAL_SERVER_ERROR)
    protected ResponseEntity<ErrorModel> genericException(Exception ex, WebRequest request) {
        log.error("genericException", ex);
        var errorModel = ErrorModel.builder()
                .httpStatus(INTERNAL_SERVER_ERROR)
                .timestamp(now())
                .message("Ocorreu um erro inesperado, tente novamente mais tarde.")
                .build();
        return new ResponseEntity<>(errorModel, INTERNAL_SERVER_ERROR);
    }

    @ExceptionHandler(value = NotFoundException.class)
    @ResponseStatus(NOT_FOUND)
    protected ResponseEntity<ErrorModel> handleConflict(NotFoundException ex, WebRequest request) {
        log.error("not found", ex);
        var errorModel = ErrorModel.builder()
                .httpStatus(NOT_FOUND)
                .timestamp(now())
                .message(ex.getMessage())
                .build();
        return new ResponseEntity<>(errorModel, NOT_FOUND);
    }

    @ExceptionHandler(value = KeyAlreadyExistsException.class)
    @ResponseStatus(CONFLICT)
    protected ResponseEntity<ErrorModel> handleKeyAlreadyExists(KeyAlreadyExistsException ex, WebRequest request) {
        var errorModel = ErrorModel.builder()
                .httpStatus(CONFLICT)
                .timestamp(now())
                .message(ex.getMessage())
                .build();
        return new ResponseEntity<>(errorModel, CONFLICT);
    }

    @ExceptionHandler(value = BadRequestException.class)
    @ResponseStatus(BAD_REQUEST)
    protected ResponseEntity<ErrorModel> handleBadRequest(BadRequestException ex, WebRequest request) {
        var errorModel = ErrorModel.builder()
                .httpStatus(BAD_REQUEST)
                .timestamp(now())
                .message(ex.getMessage())
                .build();
        return new ResponseEntity<>(errorModel, BAD_REQUEST);
    }

    @ExceptionHandler(value = ConflictException.class)
    @ResponseStatus(CONFLICT)
    protected ResponseEntity<ErrorModel> handleConflictException(ConflictException ex, WebRequest request) {
        var errorModel = ErrorModel.builder()
                .httpStatus(CONFLICT)
                .timestamp(now())
                .message(ex.getMessage())
                .build();
        return new ResponseEntity<>(errorModel, CONFLICT);
    }

    @ExceptionHandler(value = UnprocessableEntityException.class)
    @ResponseStatus(UNPROCESSABLE_ENTITY)
    protected ResponseEntity<ErrorModel> handleUnprocessableEntityException(UnprocessableEntityException ex,
                                                                             WebRequest request) {
        var errorModel = ErrorModel.builder()
                .httpStatus(UNPROCESSABLE_ENTITY)
                .timestamp(now())
                .message(ex.getMessage())
                .build();
        return new ResponseEntity<>(errorModel, UNPROCESSABLE_ENTITY);
    }

    /** A parameter or field outside its limits is a malformed request (400), like a body that fails @Valid. */
    @ExceptionHandler(value = {ConstraintViolationException.class, ConstraintDeclarationException.class})
    @ResponseStatus(BAD_REQUEST)
    protected ResponseEntity<ErrorModel> handleBeanValidation(Exception ex, WebRequest request) {
        var errorModel = ErrorModel.builder()
                .httpStatus(BAD_REQUEST)
                .timestamp(now())
                .message(ex.getMessage())
                .build();
        return new ResponseEntity<>(errorModel, BAD_REQUEST);
    }

    /**
     * Everything Spring MVC rejects by itself (missing header, wrong type, unreadable body) answers in the same
     * format as the rest of the API, not in its own problem+json.
     */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
                                                             HttpStatusCode statusCode, WebRequest request) {
        var message = body instanceof ProblemDetail problem && problem.getDetail() != null
                ? problem.getDetail() : ex.getMessage();
        var errorModel = ErrorModel.builder()
                .httpStatus(HttpStatus.valueOf(statusCode.value()))
                .timestamp(now())
                .message(message)
                .build();
        return new ResponseEntity<>(errorModel, headers, statusCode);
    }

    @Override //TODO -check exception return
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
                                                                  HttpHeaders headers,
                                                                  HttpStatusCode status, WebRequest request) {
        var errorModel = ErrorModel
                .builder()
                .httpStatus(HttpStatus.valueOf(status.value()))
                .timestamp(now())
                .build();
        errorModel.setErrorList(ex.getFieldErrors());
        return new ResponseEntity<>(errorModel, status);
    }
}