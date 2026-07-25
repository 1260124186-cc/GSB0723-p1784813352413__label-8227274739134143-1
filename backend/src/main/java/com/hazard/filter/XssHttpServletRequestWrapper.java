package com.hazard.filter;

import com.hazard.util.SecurityUtil;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StreamUtils;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * XSS请求包装器
 * 对请求参数和请求体进行XSS过滤
 */
@Slf4j
public class XssHttpServletRequestWrapper extends HttpServletRequestWrapper {
    
    /**
     * 缓存的请求体
     */
    private byte[] body;
    
    /**
     * 是否已读取请求体
     */
    private boolean bodyRead = false;
    
    public XssHttpServletRequestWrapper(HttpServletRequest request) {
        super(request);
    }
    
    /**
     * 过滤请求参数
     */
    @Override
    public String getParameter(String name) {
        String value = super.getParameter(name);
        return filterXss(value);
    }
    
    /**
     * 过滤请求参数数组
     */
    @Override
    public String[] getParameterValues(String name) {
        String[] values = super.getParameterValues(name);
        if (values == null) {
            return null;
        }
        
        String[] filteredValues = new String[values.length];
        for (int i = 0; i < values.length; i++) {
            filteredValues[i] = filterXss(values[i]);
        }
        return filteredValues;
    }
    
    /**
     * 过滤所有请求参数
     */
    @Override
    public Map<String, String[]> getParameterMap() {
        Map<String, String[]> originalMap = super.getParameterMap();
        Map<String, String[]> filteredMap = new HashMap<>();
        
        for (Map.Entry<String, String[]> entry : originalMap.entrySet()) {
            String[] values = entry.getValue();
            String[] filteredValues = new String[values.length];
            for (int i = 0; i < values.length; i++) {
                filteredValues[i] = filterXss(values[i]);
            }
            filteredMap.put(entry.getKey(), filteredValues);
        }
        
        return filteredMap;
    }
    
    /**
     * 过滤请求头
     */
    @Override
    public String getHeader(String name) {
        String value = super.getHeader(name);
        return filterXss(value);
    }
    
    /**
     * 获取过滤后的请求体输入流
     */
    @Override
    public ServletInputStream getInputStream() throws IOException {
        if (!bodyRead) {
            // 第一次读取，缓存并过滤请求体
            String originalBody = StreamUtils.copyToString(super.getInputStream(), StandardCharsets.UTF_8);
            String filteredBody = filterXss(originalBody);
            body = filteredBody.getBytes(StandardCharsets.UTF_8);
            bodyRead = true;
        }
        
        return new CachedServletInputStream(body);
    }
    
    /**
     * 获取过滤后的请求体Reader
     */
    @Override
    public BufferedReader getReader() throws IOException {
        return new BufferedReader(new InputStreamReader(getInputStream(), StandardCharsets.UTF_8));
    }
    
    /**
     * XSS过滤
     */
    private String filterXss(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        return SecurityUtil.filterXss(value);
    }
    
    /**
     * 缓存的ServletInputStream实现
     */
    private static class CachedServletInputStream extends ServletInputStream {
        
        private final ByteArrayInputStream inputStream;
        
        public CachedServletInputStream(byte[] body) {
            this.inputStream = new ByteArrayInputStream(body);
        }
        
        @Override
        public boolean isFinished() {
            return inputStream.available() == 0;
        }
        
        @Override
        public boolean isReady() {
            return true;
        }
        
        @Override
        public void setReadListener(ReadListener listener) {
            throw new UnsupportedOperationException();
        }
        
        @Override
        public int read() throws IOException {
            return inputStream.read();
        }
    }
}
