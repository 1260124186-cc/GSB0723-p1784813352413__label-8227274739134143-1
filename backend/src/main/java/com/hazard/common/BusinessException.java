package com.hazard.common;

/**
 * 业务异常类
 * 用于业务逻辑中的异常抛出，会被全局异常处理器捕获并返回友好提示
 */
public class BusinessException extends RuntimeException {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * 错误码
     */
    private final int code;
    
    /**
     * 错误信息
     */
    private final String message;
    
    /**
     * 错误码枚举
     */
    private ErrorCode errorCode;
    
    /**
     * 使用错误码枚举构造
     */
    public BusinessException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
        this.code = errorCode.getCode();
        this.message = errorCode.getMessage();
    }
    
    /**
     * 使用错误码枚举+自定义消息构造
     */
    public BusinessException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
        this.code = errorCode.getCode();
        this.message = message;
    }
    
    /**
     * 使用自定义code和消息构造
     */
    public BusinessException(int code, String message) {
        super(message);
        this.code = code;
        this.message = message;
    }
    
    /**
     * 使用消息构造（默认系统错误码）
     */
    public BusinessException(String message) {
        super(message);
        this.code = ErrorCode.SYSTEM_ERROR.getCode();
        this.message = message;
    }
    
    public int getCode() {
        return code;
    }
    
    @Override
    public String getMessage() {
        return message;
    }
    
    public ErrorCode getErrorCode() {
        return errorCode;
    }
    
    /**
     * 静态工厂方法 - 快速创建异常
     */
    public static BusinessException of(ErrorCode errorCode) {
        return new BusinessException(errorCode);
    }
    
    /**
     * 静态工厂方法 - 快速创建异常（自定义消息）
     */
    public static BusinessException of(ErrorCode errorCode, String message) {
        return new BusinessException(errorCode, message);
    }
    
    /**
     * 静态工厂方法 - 参数错误
     */
    public static BusinessException paramError(String message) {
        return new BusinessException(ErrorCode.PARAM_ERROR, message);
    }
    
    /**
     * 静态工厂方法 - 数据不存在
     */
    public static BusinessException notFound(String message) {
        return new BusinessException(ErrorCode.DATA_NOT_FOUND, message);
    }
    
    /**
     * 静态工厂方法 - 无权限
     */
    public static BusinessException accessDenied() {
        return new BusinessException(ErrorCode.ACCESS_DENIED);
    }
    
    /**
     * 静态工厂方法 - 无权限（自定义消息）
     */
    public static BusinessException accessDenied(String message) {
        return new BusinessException(ErrorCode.ACCESS_DENIED, message);
    }
}
