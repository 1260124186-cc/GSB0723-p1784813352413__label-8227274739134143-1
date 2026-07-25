package com.hazard.common;

/**
 * 统一错误码枚举
 * 错误码规则：
 * - 1xxxx: 系统级错误
 * - 2xxxx: 用户相关错误
 * - 3xxxx: 业务相关错误
 * - 4xxxx: 第三方服务错误
 */
public enum ErrorCode {

    // ==================== 成功 ====================
    SUCCESS(200, "操作成功"),

    // ==================== 系统错误 (1xxxx) ====================
    SYSTEM_ERROR(10001, "系统繁忙，请稍后重试"),
    PARAM_ERROR(10002, "参数错误"),
    PARAM_MISSING(10003, "缺少必要参数"),
    FILE_UPLOAD_ERROR(10004, "文件上传失败"),
    FILE_TYPE_ERROR(10005, "文件类型不支持"),
    FILE_SIZE_ERROR(10006, "文件大小超出限制"),
    DATA_NOT_FOUND(10007, "数据不存在"),
    DATA_ALREADY_EXISTS(10008, "数据已存在"),
    OPERATION_FAILED(10009, "操作失败"),

    // ==================== 认证授权错误 (2xxxx) ====================
    UNAUTHORIZED(20001, "未登录或登录已过期，请重新登录"),
    TOKEN_INVALID(20002, "登录凭证无效"),
    TOKEN_EXPIRED(20003, "登录已过期，请重新登录"),
    ACCESS_DENIED(20004, "无权限访问"),
    USERNAME_OR_PASSWORD_ERROR(20005, "用户名或密码错误"),
    ACCOUNT_DISABLED(20006, "账号已被禁用"),
    WX_LOGIN_ERROR(20007, "微信登录失败"),

    // ==================== 业务错误 (3xxxx) ====================
    // 隐患相关
    HAZARD_NOT_FOUND(30001, "隐患不存在"),
    HAZARD_STATUS_ERROR(30002, "隐患状态不允许此操作"),
    HAZARD_ALREADY_PUSHED(30003, "隐患已推送，无法重复推送"),
    HAZARD_LEVEL_MAX(30004, "已达到最高推送层级"),
    HAZARD_NOT_ASSIGNED(30005, "请先指派整改人"),
    HAZARD_CANNOT_RECTIFY(30006, "当前状态不能提交整改"),
    HAZARD_CANNOT_REVIEW(30007, "当前状态不能复查"),
    HAZARD_CANNOT_ACCEPT(30008, "当前状态不能验收"),

    // 用户相关
    USER_NOT_FOUND(30101, "用户不存在"),
    USER_LEVEL_ERROR(30102, "用户层级错误"),
    USER_NO_PERMISSION(30103, "用户无权限执行此操作"),
    ASSIGNEE_LEVEL_ERROR(30104, "整改人层级必须低于当前处理层级"),

    // 法规相关
    REGULATION_NOT_FOUND(30201, "法规不存在"),
    REGULATION_CODE_EXISTS(30202, "法规编号已存在"),

    // ==================== 第三方服务错误 (4xxxx) ====================
    AI_SERVICE_ERROR(40001, "AI服务调用失败"),
    AI_ANALYZE_ERROR(40002, "AI分析失败，请重试"),
    WX_API_ERROR(40003, "微信接口调用失败"),
    WX_SUBSCRIBE_ERROR(40004, "订阅消息发送失败"),

    // ==================== 停工窗口错误 (303xx) ====================
    WINDOW_NO_INVALID(30301, "停工窗口编号格式不正确，应为 JG-装置简称-YYYYMMDD-NN"),
    WINDOW_DEVICE_INVALID(30302, "装置简称不正确，仅支持 YLQ1/YLQ2/FCT/GY"),
    WINDOW_AREA_LEVEL_INVALID(30303, "区域等级不正确，仅支持 甲/乙/丙"),
    WINDOW_CATEGORY_INVALID(30304, "停工隐患分类不正确"),
    WINDOW_CHECK_POINT_REQUIRED(30305, "停工窗口隐患必须填写检查点位"),
    WINDOW_DEADLINE_FORBIDDEN(30306, "班组长及以上角色才允许放宽整改时限"),
    HAZARD_CANNOT_RECHECK(30307, "当前状态不能复核"),
    RECHECK_REASON_REQUIRED(30308, "复核不通过必须填写原因"),
    HAZARD_NOT_SHUTDOWN(30309, "该隐患不属于停工窗口记录");

    /**
     * 错误码
     */
    private final int code;

    /**
     * 错误信息
     */
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }

    /**
     * 根据code获取ErrorCode
     */
    public static ErrorCode fromCode(int code) {
        for (ErrorCode errorCode : values()) {
            if (errorCode.getCode() == code) {
                return errorCode;
            }
        }
        return SYSTEM_ERROR;
    }
}
