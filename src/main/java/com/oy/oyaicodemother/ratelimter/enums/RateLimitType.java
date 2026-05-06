package com.oy.oyaicodemother.ratelimter.enums;

/**
 * 限؜؜؜流类型枚举，支持接口、用户、‍多‍个维度的限流
 */
public enum RateLimitType {
    
    /**
     * 接口级别限流
     */
    API,
    
    /**
     * 用户级别限流
     */
    USER,
    
    /**
     * IP级别限流
     */
    IP
}
