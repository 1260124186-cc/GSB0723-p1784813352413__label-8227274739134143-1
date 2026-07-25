package com.hazard.aspect;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hazard.entity.OperationLog;
import com.hazard.mapper.OperationLogMapper;
import com.hazard.util.UserContext;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.*;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * AOP日志切面
 */
@Aspect
@Component
@Slf4j
@RequiredArgsConstructor
public class LogAspect {
    
    private final OperationLogMapper operationLogMapper;
    private final ObjectMapper objectMapper;
    
    @Pointcut("execution(* com.hazard.controller..*.*(..))")
    public void controllerPointcut() {}
    
    @Around("controllerPointcut()")
    public Object around(ProceedingJoinPoint point) throws Throwable {
        String traceId = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        
        HttpServletRequest request = getRequest();
        String uri = request != null ? request.getRequestURI() : "unknown";
        String method = request != null ? request.getMethod() : "unknown";
        String ip = request != null ? getClientIp(request) : "unknown";
        
        MethodSignature signature = (MethodSignature) point.getSignature();
        String className = point.getTarget().getClass().getSimpleName();
        String methodName = signature.getName();
        
        long startTime = System.currentTimeMillis();
        log.info("[{}] 请求开始 | {} {} | {}.{} | IP: {}", 
                traceId, method, uri, className, methodName, ip);
        
        Object result = null;
        Throwable exception = null;
        
        try {
            result = point.proceed();
            return result;
        } catch (Throwable e) {
            exception = e;
            throw e;
        } finally {
            long costTime = System.currentTimeMillis() - startTime;
            
            if (exception != null) {
                log.error("[{}] 请求异常 | 耗时: {}ms | 异常: {}", 
                        traceId, costTime, exception.getMessage());
            } else {
                if (costTime > 3000) {
                    log.warn("[{}] 请求结束 | 耗时: {}ms (慢请求)", traceId, costTime);
                } else {
                    log.info("[{}] 请求结束 | 耗时: {}ms", traceId, costTime);
                }
            }
            
            // 保存操作日志（仅写操作）
            if (isWriteOperation(method)) {
                saveOperationLog(point, request, exception);
            }
        }
    }
    
    private boolean isWriteOperation(String method) {
        return "POST".equalsIgnoreCase(method) || 
               "PUT".equalsIgnoreCase(method) || 
               "DELETE".equalsIgnoreCase(method);
    }
    
    private void saveOperationLog(ProceedingJoinPoint point, HttpServletRequest request, Throwable exception) {
        try {
            MethodSignature signature = (MethodSignature) point.getSignature();
            String className = point.getTarget().getClass().getSimpleName();
            String methodName = signature.getName();
            
            OperationLog operationLog = new OperationLog();
            operationLog.setUserId(UserContext.getUserId());
            operationLog.setUserType(UserContext.getUserType());
            operationLog.setModule(getModuleName(className));
            operationLog.setAction(getActionName(methodName));
            operationLog.setContent(formatArgs(point.getArgs()));
            operationLog.setIp(request != null ? getClientIp(request) : null);
            operationLog.setCreateTime(LocalDateTime.now());
            
            if (exception != null) {
                operationLog.setRemark("失败: " + exception.getMessage());
            }
            
            operationLogMapper.insert(operationLog);
        } catch (Exception e) {
            log.error("保存操作日志失败", e);
        }
    }
    
    private String getModuleName(String className) {
        if (className.contains("User")) return "用户管理";
        if (className.contains("Hazard")) return "隐患管理";
        if (className.contains("Regulation")) return "法规管理";
        if (className.contains("Auth")) return "认证授权";
        if (className.contains("Log")) return "日志管理";
        return "其他";
    }
    
    private String getActionName(String methodName) {
        if (methodName.startsWith("add") || methodName.startsWith("create") || methodName.startsWith("save")) {
            return "新增";
        }
        if (methodName.startsWith("update") || methodName.startsWith("edit")) {
            return "修改";
        }
        if (methodName.startsWith("delete") || methodName.startsWith("remove")) {
            return "删除";
        }
        if (methodName.startsWith("login")) return "登录";
        if (methodName.startsWith("submit")) return "提交";
        if (methodName.startsWith("push")) return "推送";
        if (methodName.startsWith("assign")) return "指派";
        if (methodName.startsWith("rectify")) return "整改";
        if (methodName.startsWith("review")) return "复查";
        if (methodName.startsWith("accept")) return "验收";
        if (methodName.startsWith("export")) return "导出";
        return methodName;
    }
    
    private String formatArgs(Object[] args) {
        if (args == null || args.length == 0) {
            return "[]";
        }
        
        try {
            Map<String, Object> paramMap = new HashMap<>();
            for (int i = 0; i < args.length; i++) {
                Object arg = args[i];
                if (arg == null) {
                    paramMap.put("arg" + i, null);
                } else if (arg instanceof MultipartFile) {
                    MultipartFile file = (MultipartFile) arg;
                    paramMap.put("arg" + i, "File: " + file.getOriginalFilename());
                } else if (arg instanceof HttpServletRequest) {
                    continue;
                } else {
                    paramMap.put("arg" + i, arg);
                }
            }
            String json = objectMapper.writeValueAsString(paramMap);
            // 脱敏
            json = json.replaceAll("\"password\"\\s*:\\s*\"[^\"]*\"", "\"password\":\"***\"");
            return json.length() > 1000 ? json.substring(0, 1000) + "..." : json;
        } catch (Exception e) {
            return "[序列化失败]";
        }
    }
    
    private HttpServletRequest getRequest() {
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        return attributes != null ? attributes.getRequest() : null;
    }
    
    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("X-Real-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }
}
