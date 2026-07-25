package com.hazard.util;

import lombok.extern.slf4j.Slf4j;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.Base64;
import java.util.Iterator;

/**
 * 图片处理工具类
 * 提供图片压缩、缩略图生成、格式转换等功能
 */
@Slf4j
public class ImageUtil {
    
    /**
     * 默认最大宽度
     */
    private static final int DEFAULT_MAX_WIDTH = 1920;
    
    /**
     * 默认最大高度
     */
    private static final int DEFAULT_MAX_HEIGHT = 1080;
    
    /**
     * 默认压缩质量
     */
    private static final float DEFAULT_QUALITY = 0.8f;
    
    /**
     * 缩略图默认宽度
     */
    private static final int THUMBNAIL_WIDTH = 200;
    
    /**
     * 缩略图默认高度
     */
    private static final int THUMBNAIL_HEIGHT = 200;
    
    /**
     * 压缩图片
     *
     * @param file 原始图片文件
     * @return 压缩后的字节数组
     */
    public static byte[] compress(MultipartFile file) throws IOException {
        return compress(file, DEFAULT_MAX_WIDTH, DEFAULT_MAX_HEIGHT, DEFAULT_QUALITY);
    }
    
    /**
     * 压缩图片
     *
     * @param file      原始图片文件
     * @param maxWidth  最大宽度
     * @param maxHeight 最大高度
     * @param quality   压缩质量 (0-1)
     * @return 压缩后的字节数组
     */
    public static byte[] compress(MultipartFile file, int maxWidth, int maxHeight, float quality) throws IOException {
        BufferedImage originalImage = ImageIO.read(file.getInputStream());
        if (originalImage == null) {
            throw new IOException("无法读取图片文件");
        }
        
        // 计算新尺寸
        int originalWidth = originalImage.getWidth();
        int originalHeight = originalImage.getHeight();
        
        // 如果图片已经足够小，不需要调整尺寸
        int newWidth = originalWidth;
        int newHeight = originalHeight;
        
        if (originalWidth > maxWidth || originalHeight > maxHeight) {
            double widthRatio = (double) maxWidth / originalWidth;
            double heightRatio = (double) maxHeight / originalHeight;
            double ratio = Math.min(widthRatio, heightRatio);
            
            newWidth = (int) (originalWidth * ratio);
            newHeight = (int) (originalHeight * ratio);
        }
        
        // 缩放图片
        BufferedImage resizedImage = resizeImage(originalImage, newWidth, newHeight);
        
        // 压缩并返回
        return compressToBytes(resizedImage, quality);
    }
    
    /**
     * 生成缩略图
     *
     * @param file 原始图片文件
     * @return 缩略图字节数组
     */
    public static byte[] generateThumbnail(MultipartFile file) throws IOException {
        return generateThumbnail(file, THUMBNAIL_WIDTH, THUMBNAIL_HEIGHT);
    }
    
    /**
     * 生成缩略图
     *
     * @param file   原始图片文件
     * @param width  缩略图宽度
     * @param height 缩略图高度
     * @return 缩略图字节数组
     */
    public static byte[] generateThumbnail(MultipartFile file, int width, int height) throws IOException {
        BufferedImage originalImage = ImageIO.read(file.getInputStream());
        if (originalImage == null) {
            throw new IOException("无法读取图片文件");
        }
        
        // 计算裁剪区域（居中裁剪）
        int originalWidth = originalImage.getWidth();
        int originalHeight = originalImage.getHeight();
        
        double targetRatio = (double) width / height;
        double originalRatio = (double) originalWidth / originalHeight;
        
        int cropWidth, cropHeight, cropX, cropY;
        
        if (originalRatio > targetRatio) {
            // 原图更宽，裁剪左右
            cropHeight = originalHeight;
            cropWidth = (int) (cropHeight * targetRatio);
            cropX = (originalWidth - cropWidth) / 2;
            cropY = 0;
        } else {
            // 原图更高，裁剪上下
            cropWidth = originalWidth;
            cropHeight = (int) (cropWidth / targetRatio);
            cropX = 0;
            cropY = (originalHeight - cropHeight) / 2;
        }
        
        // 裁剪
        BufferedImage croppedImage = originalImage.getSubimage(cropX, cropY, cropWidth, cropHeight);
        
        // 缩放
        BufferedImage thumbnail = resizeImage(croppedImage, width, height);
        
        return compressToBytes(thumbnail, 0.9f);
    }
    
    /**
     * 缩放图片
     */
    private static BufferedImage resizeImage(BufferedImage original, int width, int height) {
        BufferedImage resized = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = resized.createGraphics();
        
        // 设置高质量渲染
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        
        // 填充白色背景（防止PNG透明背景变黑）
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, width, height);
        
        // 绘制缩放后的图片
        g.drawImage(original, 0, 0, width, height, null);
        g.dispose();
        
        return resized;
    }
    
    /**
     * 将BufferedImage压缩为字节数组
     */
    private static byte[] compressToBytes(BufferedImage image, float quality) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpg");
        if (!writers.hasNext()) {
            throw new IOException("不支持的图片格式");
        }
        
        ImageWriter writer = writers.next();
        
        try (ImageOutputStream ios = ImageIO.createImageOutputStream(baos)) {
            writer.setOutput(ios);
            
            ImageWriteParam param = writer.getDefaultWriteParam();
            if (param.canWriteCompressed()) {
                param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                param.setCompressionQuality(quality);
            }
            
            writer.write(null, new IIOImage(image, null, null), param);
        } finally {
            writer.dispose();
        }
        
        return baos.toByteArray();
    }
    
    /**
     * 将图片转换为Base64
     *
     * @param file 图片文件
     * @return Base64字符串
     */
    public static String toBase64(MultipartFile file) throws IOException {
        byte[] bytes = file.getBytes();
        String base64 = Base64.getEncoder().encodeToString(bytes);
        String contentType = file.getContentType();
        return "data:" + contentType + ";base64," + base64;
    }
    
    /**
     * 将字节数组转换为Base64
     */
    public static String toBase64(byte[] bytes, String contentType) {
        String base64 = Base64.getEncoder().encodeToString(bytes);
        return "data:" + contentType + ";base64," + base64;
    }
    
    /**
     * 获取图片尺寸
     */
    public static int[] getImageSize(MultipartFile file) throws IOException {
        BufferedImage image = ImageIO.read(file.getInputStream());
        if (image == null) {
            throw new IOException("无法读取图片文件");
        }
        return new int[]{image.getWidth(), image.getHeight()};
    }
    
    /**
     * 判断是否为支持的图片格式
     */
    public static boolean isValidImageType(String contentType) {
        if (contentType == null) return false;
        return contentType.equals("image/jpeg") ||
               contentType.equals("image/png") ||
               contentType.equals("image/gif") ||
               contentType.equals("image/webp");
    }
    
    /**
     * 获取文件扩展名
     */
    public static String getExtension(String filename) {
        if (filename == null || !filename.contains(".")) {
            return "";
        }
        return filename.substring(filename.lastIndexOf(".")).toLowerCase();
    }
}
