package com.hazard.interceptor;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hazard.common.Result;
import com.hazard.util.JwtUtil;
import com.hazard.util.UserContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.PrintWriter;

/**
 * JWT拦截器
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class JwtInterceptor implements HandlerInterceptor {
    
    private final JwtUtil jwtUtil;
    private final ObjectMapper objectMapper;
    
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        // OPTIONS请求直接放行
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        
        // 从请求头获取Token
        String authHeader = request.getHeader("Authorization");
        
        if (!StringUtils.hasText(authHeader)) {
            writeUnauthorizedResponse(response, "请先登录");
            return false;
        }
        
        // 移除Bearer前缀
        String token = authHeader;
        if (authHeader.startsWith("Bearer ")) {
            token = authHeader.substring(7);
        }
        
        // 验证Token
        if (!jwtUtil.validateToken(token)) {
            writeUnauthorizedResponse(response, "登录已过期，请重新登录");
            return false;
        }
        
        // 解析Token，设置用户上下文
        try {
            Long userId = jwtUtil.getUserId(token);
            String userType = jwtUtil.getUserType(token);
            
            UserContext.setUserId(userId);
            UserContext.setUserType(userType);
            
            return true;
        } catch (Exception e) {
            log.error("解析Token失败", e);
            writeUnauthorizedResponse(response, "登录凭证无效");
            return false;
        }
    }
    
    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        // 清理用户上下文
        UserContext.clear();
    }
    
    /**
     * 写入未授权响应
     */
    private void writeUnauthorizedResponse(HttpServletResponse response, String message) throws Exception {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");
        
        Result<?> result = Result.unauthorized(message);
        
        PrintWriter writer = response.getWriter();
        writer.write(objectMapper.writeValueAsString(result));
        writer.flush();
    }
}
