package com.hazard.common;

/**
 * 系统常量定义
 * 集中管理所有业务常量，便于维护和扩展
 */
public final class Constants {

    private Constants() {}

    // ==================== 用户相关 ====================

    /** 用户状态-禁用 */
    public static final int USER_STATUS_DISABLED = 0;
    /** 用户状态-启用 */
    public static final int USER_STATUS_ENABLED = 1;

    /** 用户类型-小程序用户 */
    public static final String USER_TYPE_USER = "wx";
    /** 用户类型-管理员 */
    public static final String USER_TYPE_ADMIN = "admin";

    /** 用户最小层级 */
    public static final int USER_LEVEL_MIN = 1;
    /** 用户最大层级 */
    public static final int USER_LEVEL_MAX = 5;

    /** 消息状态-待发送 */
    public static final int MSG_STATUS_PENDING = 0;
    /** 消息状态-已发送 */
    public static final int MSG_STATUS_SENT = 1;
    /** 消息状态-发送失败 */
    public static final int MSG_STATUS_FAILED = 2;

    /**
     * 用户状态
     */
    public static final class UserStatus {
        public static final int DISABLED = 0;
        public static final int ENABLED = 1;
        private UserStatus() {}
    }

    /**
     * 用户类型
     */
    public static final class UserType {
        public static final String WX_USER = "wx";
        public static final String ADMIN = "admin";
        private UserType() {}
    }

    /**
     * 用户层级
     */
    public static final class UserLevel {
        public static final int LEVEL_1 = 1;
        public static final int LEVEL_2 = 2;
        public static final int LEVEL_3 = 3;
        public static final int LEVEL_4 = 4;
        public static final int LEVEL_5 = 5;
        public static final int MAX_LEVEL = 5;
        private UserLevel() {}

        public static String getLevelName(int level) {
            return switch (level) {
                case LEVEL_1 -> "一线员工";
                case LEVEL_2 -> "班组长";
                case LEVEL_3 -> "车间主任";
                case LEVEL_4 -> "安全主管";
                case LEVEL_5 -> "厂长/经理";
                default -> "未知";
            };
        }
    }

    // ==================== 隐患相关 ====================

    /**
     * 隐患状态
     */
    public static final class HazardStatus {
        public static final int PENDING = 0;
        public static final int PUSHED = 1;
        public static final int RECTIFYING = 2;
        public static final int REVIEWING = 3;
        public static final int ACCEPTING = 4;
        public static final int CLOSED = 5;
        private HazardStatus() {}

        public static String getStatusName(int status) {
            return switch (status) {
                case PENDING -> "待处理";
                case PUSHED -> "已推送";
                case RECTIFYING -> "整改中";
                case REVIEWING -> "待复查";
                case ACCEPTING -> "待验收";
                case CLOSED -> "已闭环";
                default -> "未知";
            };
        }

        public static String getStatusClass(int status) {
            return switch (status) {
                case PENDING -> "status-pending";
                case PUSHED -> "status-pushed";
                case RECTIFYING -> "status-rectifying";
                case REVIEWING -> "status-reviewing";
                case ACCEPTING -> "status-accepting";
                case CLOSED -> "status-closed";
                default -> "status-unknown";
            };
        }

        public static boolean isValid(int status) {
            return status >= PENDING && status <= CLOSED;
        }
    }

    /**
     * 隐患图片类型
     */
    public static final class ImageType {
        public static final int REPORT = 1;
        public static final int RECTIFY = 2;
        private ImageType() {}

        public static String getTypeName(int type) {
            return switch (type) {
                case REPORT -> "上报图片";
                case RECTIFY -> "整改图片";
                default -> "未知";
            };
        }
    }

    /**
     * 操作日志动作
     */
    public static final class LogAction {
        public static final String CREATE = "create";
        public static final String PUSH = "push";
        public static final String ASSIGN = "assign";
        public static final String RECTIFY = "rectify";
        public static final String REVIEW = "review";
        public static final String ACCEPT = "accept";
        public static final String CLOSE = "close";
        public static final String VIEW = "view";
        public static final String EXPORT = "export";
        private LogAction() {}

        public static String getActionName(String action) {
            return switch (action) {
                case CREATE -> "上报";
                case PUSH -> "推送";
                case ASSIGN -> "指派";
                case RECTIFY -> "整改";
                case REVIEW -> "复查";
                case ACCEPT -> "验收";
                case CLOSE -> "关闭";
                case VIEW -> "查看";
                case EXPORT -> "导出";
                default -> action;
            };
        }
    }

    /**
     * 严重度
     */
    public static final class Severity {
        public static final int GENERAL = 1;
        public static final int MAJOR = 2;
        public static final int CRITICAL = 3;
        public static final int SEVERE = 4;

        private Severity() {}

        public static String getSeverityName(int severity) {
            return switch (severity) {
                case GENERAL -> "一般";
                case MAJOR -> "较大";
                case CRITICAL -> "重大";
                case SEVERE -> "特别重大";
                default -> "未知";
            };
        }

        public static String getSeverityClass(int severity) {
            return switch (severity) {
                case GENERAL -> "severity-general";
                case MAJOR -> "severity-major";
                case CRITICAL -> "severity-critical";
                case SEVERE -> "severity-severe";
                default -> "severity-unknown";
            };
        }

        public static boolean isValid(int severity) {
            return severity >= GENERAL && severity <= SEVERE;
        }
    }

    /**
     * 审批状态
     */
    public static final class ApprovalStatus {
        public static final int NONE = 0;
        public static final int PENDING = 1;
        public static final int PROCESSING = 2;
        public static final int APPROVED = 3;
        public static final int REJECTED = 4;

        private ApprovalStatus() {}

        public static String getStatusName(int status) {
            return switch (status) {
                case NONE -> "无需审批";
                case PENDING -> "待审批";
                case PROCESSING -> "审批中";
                case APPROVED -> "已通过";
                case REJECTED -> "已驳回";
                default -> "未知";
            };
        }

        public static String getStatusClass(int status) {
            return switch (status) {
                case NONE -> "approval-none";
                case PENDING -> "approval-pending";
                case PROCESSING -> "approval-processing";
                case APPROVED -> "approval-approved";
                case REJECTED -> "approval-rejected";
                default -> "approval-unknown";
            };
        }
    }

    /**
     * 审批结果
     */
    public static final class ApprovalResult {
        public static final int APPROVED = 1;
        public static final int REJECTED = 2;

        private ApprovalResult() {}

        public static String getResultName(int result) {
            return result == APPROVED ? "通过" : "驳回";
        }
    }

    /**
     * 获取隐患状态描述
     */
    public static String getHazardStatusDesc(Integer status) {
        if (status == null) return "未知";
        return HazardStatus.getStatusName(status);
    }
}
