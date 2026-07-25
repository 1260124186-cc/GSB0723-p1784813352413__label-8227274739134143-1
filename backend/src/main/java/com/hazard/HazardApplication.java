package com.hazard;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.retry.annotation.EnableRetry;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 隐患排查系统启动类
 * 
 * @author hazard-inspection
 * @version 1.0.0
 */
@SpringBootApplication
@MapperScan("com.hazard.mapper")
@ConfigurationPropertiesScan("com.hazard.config.properties")
@EnableAsync          // 启用异步处理
@EnableRetry          // 启用重试机制
@EnableScheduling     // 启用定时任务
public class HazardApplication {
    
    public static void main(String[] args) {
        SpringApplication.run(HazardApplication.class, args);
        System.out.println("""
            
            ╔═══════════════════════════════════════════════════════════╗
            ║                                                           ║
            ║     隐患排查系统启动成功！                                   ║
            ║     Hazard Inspection System Started Successfully!        ║
            ║                                                           ║
            ║     管理后台: http://localhost:8081                        ║
            ║     接口文档: http://localhost:8080/swagger-ui.html       ║
            ║     健康检查: http://localhost:8080/actuator/health       ║
            ║                                                           ║
            ╚═══════════════════════════════════════════════════════════╝
            
            """);
    }
}
