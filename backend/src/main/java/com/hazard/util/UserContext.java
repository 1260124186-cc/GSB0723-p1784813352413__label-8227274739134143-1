package com.hazard.util;

/**
 * 用户上下文工具类
 * 使用 ThreadLocal 存储当前请求的用户信息
 * 在拦截器中设置,在业务代码中获取
 */
public class UserContext {
    
    /**
     * 存储用户ID
     */
    private static final ThreadLocal<Long> USER_ID = new ThreadLocal<>();
    
    /**
     * 存储用户类型
     */
    private static final ThreadLocal<String> USER_TYPE = new ThreadLocal<>();
    
    /**
     * 设置用户ID
     */
    public static void setUserId(Long userId) {
        USER_ID.set(userId);
    }
    
    /**
     * 获取用户ID
     */
    public static Long getUserId() {
        return USER_ID.get();
    }
    
    /**
     * 设置用户类型
     */
    public static void setUserType(String userType) {
        USER_TYPE.set(userType);
    }
    
    /**
     * 获取用户类型
     */
    public static String getUserType() {
        return USER_TYPE.get();
    }
    
    /**
     * 清除上下文
     * 在请求结束后调用,防止内存泄漏
     */
    public static void clear() {
        USER_ID.remove();
        USER_TYPE.remove();
    }
}
