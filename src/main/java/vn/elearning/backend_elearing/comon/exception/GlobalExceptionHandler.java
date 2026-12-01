package vn.elearning.backend_elearing.comon.exception;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.authentication.AccountStatusException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import vn.elearning.backend_elearing.comon.dto.ErrorResponse;

import java.time.Instant;
import java.util.List;

@RestControllerAdvice
@RequiredArgsConstructor
public class GlobalExceptionHandler {
    @ExceptionHandler({BadCredentialsException.class, AccountStatusException.class})
    public ResponseEntity<ErrorResponse> handleAuthenticationException(AuthenticationException ex, WebRequest request) {
        return handleAppException(new AppException(ErrorCode.AUTHENTICATION_FAILED), request);
    }

    //Xu ly exception do user định nghĩa
    @ExceptionHandler(AppException.class)
    public ResponseEntity<ErrorResponse> handleAppException(AppException ex, WebRequest request) {
        ErrorCode errorCode = ex.getErrorCode();
        String path = request.getDescription(false)
                .replace("uri=","");

        ErrorResponse response = ErrorResponse.builder()
                .code(errorCode.getCode())
                .message(errorCode.getMessage())
                .error(errorCode.getStatus().getReasonPhrase())
                .timestamp(Instant.now())
                .path(path)
                .errors(ex.getDetails())
                .build();
        return ResponseEntity.status(errorCode.getStatus()).body(response);
    }

    //xu ly valid tham so
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleMethodArgumentNotValidException(MethodArgumentNotValidException ex, WebRequest request) {
        BindingResult bindingResult = ex.getBindingResult();
        List<FieldError> fieldErrors = bindingResult.getFieldErrors();
        List<String> messages = fieldErrors.stream()
                .map(FieldError::getDefaultMessage)
                .toList();

        String path = request.getDescription(false)
                .replace("uri=","");

        ErrorResponse response = ErrorResponse.builder()
                .code(HttpStatus.BAD_REQUEST.value())
                .error(HttpStatus.BAD_REQUEST.getReasonPhrase())
                .message((messages.size()>1)? messages.toString() : messages.get(0))
                .timestamp(Instant.now())
                .path(path)
                .build();

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleInvalidRequest(
            HttpMessageNotReadableException exception, WebRequest request) {
        return handleAppException(new AppException(ErrorCode.INVALID_REQUEST), request);
    }

    //xu ly loi khong xac dinh
    public ResponseEntity<ErrorResponse> handleException(Exception exception, WebRequest request) {
        String path = request.getDescription(false)
                .replace("uri=","");
        ErrorCode  errorCode = ErrorCode.UNCATEGORIZED_EXCEPTION;
        ErrorResponse response = ErrorResponse.builder()
                .code(errorCode.getCode())
                .message(errorCode.getMessage())
                .error(errorCode.getStatus().getReasonPhrase())
                .timestamp(Instant.now())
                .path(path)
                .build();
        return ResponseEntity.status(errorCode.getStatus()).body(response);

    }

}
