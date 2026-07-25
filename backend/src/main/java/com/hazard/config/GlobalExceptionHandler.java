package com.hazard.config;

import com.hazard.common.BusinessException;
import com.hazard.common.ErrorCode;
import com.hazard.common.Result;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.NoHandlerFoundException;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 全局异常处理器
 * 统一处理所有异常，返回友好的错误提示
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {
    
    /**
     * 处理业务异常
     * 这是最常见的异常，由业务代码主动抛出
     */
    @ExceptionHandler(BusinessException.class)
    public Result<?> handleBusinessException(BusinessException e, HttpServletRequest request) {
        log.warn("业务异常 | URI: {} | Code: {} | Message: {}", 
                request.getRequestURI(), e.getCode(), e.getMessage());
        return Result.error(e.getCode(), e.getMessage());
    }
    
    /**
     * 处理参数校验异常 - @Valid 注解校验失败
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<?> handleValidException(MethodArgumentNotValidException e, HttpServletRequest request) {
        List<FieldError> fieldErrors = e.getBindingResult().getFieldErrors();
        String message = fieldErrors.stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .collect(Collectors.joining("; "));
        
        log.warn("参数校验失败 | URI: {} | Errors: {}", request.getRequestURI(), message);
        
        // 返回第一个错误的友好提示
        String firstError = fieldErrors.isEmpty() ? "参数错误" : fieldErrors.get(0).getDefaultMessage();
        return Result.error(ErrorCode.PARAM_ERROR, firstError);
    }
    
    /**
     * 处理参数校验异常 - @Validated 注解校验失败
     */
    @ExceptionHandler(ConstraintViolationException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<?> handleConstraintViolationException(ConstraintViolationException e, HttpServletRequest request) {
        Set<ConstraintViolation<?>> violations = e.getConstraintViolations();
        String message = violations.stream()
                .map(ConstraintViolation::getMessage)
                .collect(Collectors.joining("; "));
        
        log.warn("参数校验失败 | URI: {} | Errors: {}", request.getRequestURI(), message);
        
        // 返回第一个错误的友好提示
        String firstError = violations.isEmpty() ? "参数错误" : 
                violations.iterator().next().getMessage();
        return Result.error(ErrorCode.PARAM_ERROR, firstError);
    }
    
    /**
     * 处理参数绑定异常
     */
    @ExceptionHandler(BindException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<?> handleBindException(BindException e, HttpServletRequest request) {
        List<FieldError> fieldErrors = e.getBindingResult().getFieldErrors();
        String firstError = fieldErrors.isEmpty() ? "参数绑定错误" : 
                fieldErrors.get(0).getDefaultMessage();
        
        log.warn("参数绑定失败 | URI: {} | Error: {}", request.getRequestURI(), firstError);
        return Result.error(ErrorCode.PARAM_ERROR, firstError);
    }
    
    /**
     * 处理缺少请求参数异常
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<?> handleMissingServletRequestParameterException(
            MissingServletRequestParameterException e, HttpServletRequest request) {
        String message = "缺少必要参数: " + e.getParameterName();
        log.warn("缺少参数 | URI: {} | Parameter: {}", request.getRequestURI(), e.getParameterName());
        return Result.error(ErrorCode.PARAM_MISSING, message);
    }
    
    /**
     * 处理参数类型不匹配异常
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<?> handleMethodArgumentTypeMismatchException(
            MethodArgumentTypeMismatchException e, HttpServletRequest request) {
        String message = "参数类型错误: " + e.getName();
        log.warn("参数类型错误 | URI: {} | Parameter: {} | Value: {}", 
                request.getRequestURI(), e.getName(), e.getValue());
        return Result.error(ErrorCode.PARAM_ERROR, message);
    }
    
    /**
     * 处理请求体解析失败异常
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<?> handleHttpMessageNotReadableException(
            HttpMessageNotReadableException e, HttpServletRequest request) {
        log.warn("请求体解析失败 | URI: {} | Error: {}", request.getRequestURI(), e.getMessage());
        return Result.error(ErrorCode.PARAM_ERROR, "请求数据格式错误");
    }
    
    /**
     * 处理文件上传大小超限异常
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<?> handleMaxUploadSizeExceededException(
            MaxUploadSizeExceededException e, HttpServletRequest request) {
        log.warn("文件大小超限 | URI: {} | MaxSize: {}", 
                request.getRequestURI(), e.getMaxUploadSize());
        return Result.error(ErrorCode.FILE_SIZE_ERROR, "文件大小不能超过10MB");
    }
    
    /**
     * 处理请求方法不支持异常
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    @ResponseStatus(HttpStatus.METHOD_NOT_ALLOWED)
    public Result<?> handleHttpRequestMethodNotSupportedException(
            HttpRequestMethodNotSupportedException e, HttpServletRequest request) {
        log.warn("请求方法不支持 | URI: {} | Method: {} | Supported: {}", 
                request.getRequestURI(), e.getMethod(), e.getSupportedMethods());
        return Result.error(ErrorCode.PARAM_ERROR, "不支持的请求方法: " + e.getMethod());
    }
    
    /**
     * 处理媒体类型不支持异常
     */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    @ResponseStatus(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
    public Result<?> handleHttpMediaTypeNotSupportedException(
            HttpMediaTypeNotSupportedException e, HttpServletRequest request) {
        log.warn("媒体类型不支持 | URI: {} | ContentType: {}", 
                request.getRequestURI(), e.getContentType());
        return Result.error(ErrorCode.PARAM_ERROR, "不支持的媒体类型");
    }
    
    /**
     * 处理404异常
     */
    @ExceptionHandler(NoHandlerFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Result<?> handleNoHandlerFoundException(NoHandlerFoundException e, HttpServletRequest request) {
        log.warn("接口不存在 | URI: {} | Method: {}", e.getRequestURL(), e.getHttpMethod());
        return Result.error(ErrorCode.DATA_NOT_FOUND, "接口不存在");
    }
    
    /**
     * 处理非法参数异常
     */
    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<?> handleIllegalArgumentException(IllegalArgumentException e, HttpServletRequest request) {
        log.warn("非法参数 | URI: {} | Message: {}", request.getRequestURI(), e.getMessage());
        return Result.error(ErrorCode.PARAM_ERROR, e.getMessage());
    }
    
    /**
     * 处理空指针异常
     */
    @ExceptionHandler(NullPointerException.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public Result<?> handleNullPointerException(NullPointerException e, HttpServletRequest request) {
        log.error("空指针异常 | URI: {} | Stack: ", request.getRequestURI(), e);
        return Result.error(ErrorCode.SYSTEM_ERROR, "系统处理异常，请稍后重试");
    }
    
    /**
     * 处理所有其他异常
     */
    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public Result<?> handleException(Exception e, HttpServletRequest request) {
        log.error("系统异常 | URI: {} | Exception: {} | Message: {}", 
                request.getRequestURI(), e.getClass().getName(), e.getMessage(), e);
        return Result.error(ErrorCode.SYSTEM_ERROR);
    }
}
