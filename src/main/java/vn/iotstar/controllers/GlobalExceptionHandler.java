package vn.iotstar.controllers;

import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AccountStatusException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleSecurityException(Exception exception) {
        int status = 500;
        String detail = "Lỗi xử lý nội bộ.";

        if (exception instanceof AccountStatusException) {
            status = 403;
            detail = "Tài khoản bị khóa hoặc không hoạt động.";
        } else if (exception instanceof AuthenticationException) {
            status = 401;
            detail = exception instanceof BadCredentialsException
                ? exception.getMessage()
                : "Thông tin đăng nhập hoặc JWT không hợp lệ.";
        } else if (exception instanceof AccessDeniedException) {
            status = 403;
            detail = "Không có quyền truy cập tài nguyên.";
        } else if (exception instanceof MethodArgumentNotValidException
            || exception instanceof HttpMessageNotReadableException) {
            status = 400;
            detail = "Dữ liệu yêu cầu không hợp lệ.";
        } else if (exception instanceof DataIntegrityViolationException) {
            status = 409;
            detail = "Email đã được đăng ký.";
        } else if (exception instanceof ResponseStatusException response) {
            status = response.getStatusCode().value();
            detail = response.getReason() != null ? response.getReason() : "Yêu cầu không hợp lệ.";
        }

        if (status == 500) {
            LoggerFactory.getLogger(getClass()).error("Request failed", exception);
        }

        ProblemDetail errorDetail = ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(status), detail);
        errorDetail.setProperty("description", detail);
        return errorDetail;
    }
}
