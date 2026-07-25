package com.hazard.util;

import lombok.extern.slf4j.Slf4j;
import org.springframework.util.DigestUtils;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.regex.Pattern;

/**
 * 安全工具类
 * 提供加密、脱敏、XSS防护等安全相关功能
 */
@Slf4j
public class SecurityUtil {
    
    /**
     * AES加密密钥（生产环境应从配置中读取）
     */
    private static final String AES_KEY = "HazardSystemKey!";
    
    /**
     * AES加密向量
     */
    private static final String AES_IV = "HazardSystemIV!!";
    
    /**
     * XSS危险字符正则
     */
    private static final Pattern XSS_PATTERN = Pattern.compile(
            "<script[^>]*?>.*?</script>|<[^>]+on\\w+\\s*=|javascript:|vbscript:|data:",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL
    );
    
    /**
     * SQL注入危险字符正则
     */
    private static final Pattern SQL_INJECTION_PATTERN = Pattern.compile(
            "('|\"|--)|(\\b(select|insert|update|delete|drop|union|exec|execute|xp_|sp_|0x)\\b)",
            Pattern.CASE_INSENSITIVE
    );
    
    // ==================== 加密解密 ====================
    
    /**
     * AES加密
     */
    public static String aesEncrypt(String data) {
        if (data == null || data.isEmpty()) {
            return data;
        }
        try {
            Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
            SecretKeySpec keySpec = new SecretKeySpec(AES_KEY.getBytes(StandardCharsets.UTF_8), "AES");
            IvParameterSpec ivSpec = new IvParameterSpec(AES_IV.getBytes(StandardCharsets.UTF_8));
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, ivSpec);
            byte[] encrypted = cipher.doFinal(data.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(encrypted);
        } catch (Exception e) {
            log.error("AES加密失败", e);
            throw new RuntimeException("加密失败", e);
        }
    }
    
    /**
     * AES解密
     */
    public static String aesDecrypt(String encryptedData) {
        if (encryptedData == null || encryptedData.isEmpty()) {
            return encryptedData;
        }
        try {
            Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
            SecretKeySpec keySpec = new SecretKeySpec(AES_KEY.getBytes(StandardCharsets.UTF_8), "AES");
            IvParameterSpec ivSpec = new IvParameterSpec(AES_IV.getBytes(StandardCharsets.UTF_8));
            cipher.init(Cipher.DECRYPT_MODE, keySpec, ivSpec);
            byte[] decrypted = cipher.doFinal(Base64.getDecoder().decode(encryptedData));
            return new String(decrypted, StandardCharsets.UTF_8);
        } catch (Exception e) {
            log.error("AES解密失败", e);
            throw new RuntimeException("解密失败", e);
        }
    }
    
    /**
     * MD5加密（不可逆，用于签名）
     */
    public static String md5(String data) {
        return DigestUtils.md5DigestAsHex(data.getBytes(StandardCharsets.UTF_8));
    }
    
    /**
     * 生成随机盐值
     */
    public static String generateSalt() {
        SecureRandom random = new SecureRandom();
        byte[] salt = new byte[16];
        random.nextBytes(salt);
        return Base64.getEncoder().encodeToString(salt);
    }
    
    // ==================== 数据脱敏 ====================
    
    /**
     * 手机号脱敏
     * 13812345678 -> 138****5678
     */
    public static String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }
    
    /**
     * 身份证号脱敏
     * 110101199001011234 -> 110101********1234
     */
    public static String maskIdCard(String idCard) {
        if (idCard == null || idCard.length() < 8) {
            return idCard;
        }
        return idCard.substring(0, 6) + "********" + idCard.substring(idCard.length() - 4);
    }
    
    /**
     * 邮箱脱敏
     * example@gmail.com -> exa***@gmail.com
     */
    public static String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return email;
        }
        int atIndex = email.indexOf("@");
        if (atIndex <= 3) {
            return "***" + email.substring(atIndex);
        }
        return email.substring(0, 3) + "***" + email.substring(atIndex);
    }
    
    /**
     * 姓名脱敏
     * 张三 -> 张*
     * 张三丰 -> 张*丰
     */
    public static String maskName(String name) {
        if (name == null || name.length() < 2) {
            return name;
        }
        if (name.length() == 2) {
            return name.charAt(0) + "*";
        }
        return name.charAt(0) + "*".repeat(name.length() - 2) + name.charAt(name.length() - 1);
    }
    
    /**
     * 银行卡号脱敏
     * 6222021234567890123 -> 6222 **** **** 0123
     */
    public static String maskBankCard(String bankCard) {
        if (bankCard == null || bankCard.length() < 8) {
            return bankCard;
        }
        return bankCard.substring(0, 4) + " **** **** " + bankCard.substring(bankCard.length() - 4);
    }
    
    // ==================== XSS防护 ====================
    
    /**
     * XSS过滤
     * 移除危险的HTML标签和属性
     */
    public static String filterXss(String input) {
        if (input == null || input.isEmpty()) {
            return input;
        }
        
        // 移除脚本标签和事件处理器
        String filtered = XSS_PATTERN.matcher(input).replaceAll("");
        
        // HTML实体编码
        filtered = filtered.replace("&", "&amp;")
                          .replace("<", "&lt;")
                          .replace(">", "&gt;")
                          .replace("\"", "&quot;")
                          .replace("'", "&#x27;");
        
        return filtered;
    }
    
    /**
     * 检测是否包含XSS攻击
     */
    public static boolean containsXss(String input) {
        if (input == null || input.isEmpty()) {
            return false;
        }
        return XSS_PATTERN.matcher(input).find();
    }
    
    // ==================== SQL注入防护 ====================
    
    /**
     * 检测是否包含SQL注入风险
     */
    public static boolean containsSqlInjection(String input) {
        if (input == null || input.isEmpty()) {
            return false;
        }
        return SQL_INJECTION_PATTERN.matcher(input).find();
    }
    
    /**
     * 过滤SQL注入风险字符
     */
    public static String filterSqlInjection(String input) {
        if (input == null || input.isEmpty()) {
            return input;
        }
        return SQL_INJECTION_PATTERN.matcher(input).replaceAll("");
    }
    
    // ==================== 验证 ====================
    
    /**
     * 验证手机号格式
     */
    public static boolean isValidPhone(String phone) {
        if (phone == null) return false;
        return phone.matches("^1[3-9]\\d{9}$");
    }
    
    /**
     * 验证邮箱格式
     */
    public static boolean isValidEmail(String email) {
        if (email == null) return false;
        return email.matches("^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$");
    }
    
    /**
     * 验证身份证号格式（简单验证）
     */
    public static boolean isValidIdCard(String idCard) {
        if (idCard == null) return false;
        return idCard.matches("^\\d{17}[\\dXx]$");
    }
    
    /**
     * 验证密码强度
     * 要求：至少8位，包含大小写字母和数字
     */
    public static boolean isStrongPassword(String password) {
        if (password == null || password.length() < 8) {
            return false;
        }
        boolean hasUpper = password.matches(".*[A-Z].*");
        boolean hasLower = password.matches(".*[a-z].*");
        boolean hasDigit = password.matches(".*\\d.*");
        return hasUpper && hasLower && hasDigit;
    }
}
