package com.hazard.service;

/**
 * 订阅消息服务接口
 */
public interface SubscribeMessageService {
    
    /**
     * 发送隐患通知
     * @param openid 用户openid
     * @param hazardNo 隐患编号
     * @param title 通知标题
     * @param content 通知内容
     */
    void sendHazardNotification(String openid, String hazardNo, String title, String content);
}
