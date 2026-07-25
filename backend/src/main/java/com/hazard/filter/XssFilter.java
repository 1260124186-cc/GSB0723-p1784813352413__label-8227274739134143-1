package com.hazard.filter;

import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;

/**
 * XSS过滤器
 * 过滤请求参数中的XSS攻击字符
 */
@Slf4j
public class XssFilter implements Filter {
    
    @Override
    public void init(FilterConfig filterConfig) throws ServletException {
        log.info("XSS过滤器初始化");
    }
    
    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        
        String contentType = httpRequest.getContentType();
        
        // 以下类型请求不进行XSS过滤：
        // 1. 文件上传请求 (multipart/form-data)
        // 2. JSON请求 (application/json) - 避免破坏JSON格式
        if (contentType != null && 
            (contentType.contains("multipart/form-data") || 
             contentType.contains("application/json"))) {
            chain.doFilter(request, response);
            return;
        }
        
        // 使用XSS包装器包装请求
        XssHttpServletRequestWrapper xssRequest = new XssHttpServletRequestWrapper(httpRequest);
        chain.doFilter(xssRequest, response);
    }
    
    @Override
    public void destroy() {
        log.info("XSS过滤器销毁");
    }
}
