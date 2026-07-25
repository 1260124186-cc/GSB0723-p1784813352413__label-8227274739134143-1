package com.hazard.config;

import com.hazard.interceptor.JwtInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web MVC 配置
 * 配置跨域、拦截器、静态资源等
 */
@Configuration
@RequiredArgsConstructor
public class WebMvcConfig implements WebMvcConfigurer {
    
    private final JwtInterceptor jwtInterceptor;
    
    @Value("${file.upload-path}")
    private String uploadPath;
    
    @Value("${file.access-prefix}")
    private String accessPrefix;
    
    /**
     * 配置跨域
     * 允许前端(管理后台/小程序)跨域访问
     */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOriginPatterns("*")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true)
                .maxAge(3600);
    }
    
    /**
     * 配置拦截器
     * JWT Token 验证拦截器
     */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(jwtInterceptor)
                .addPathPatterns("/api/**")
                // 排除登录接口
                .excludePathPatterns(
                        "/api/wx/login",
                        "/api/admin/login",
                        "/uploads/**"
                );
    }
    
    /**
     * 配置静态资源映射
     * 映射上传文件目录
     */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // 映射上传文件访问路径
        // 确保路径以 / 结尾
        String resourcePath = uploadPath.endsWith("/") ? uploadPath : uploadPath + "/";
        String urlPattern = accessPrefix.endsWith("/") ? accessPrefix + "**" : accessPrefix + "/**";
        
        registry.addResourceHandler(urlPattern)
                .addResourceLocations("file:" + resourcePath);
    }
}
