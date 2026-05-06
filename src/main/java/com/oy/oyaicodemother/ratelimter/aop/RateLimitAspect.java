package com.oy.oyaicodemother.ratelimter.aop;

import com.oy.oyaicodemother.exception.BusinessException;
import com.oy.oyaicodemother.exception.ErrorCode;
import com.oy.oyaicodemother.model.entity.User;
import com.oy.oyaicodemother.ratelimter.annotation.RateLimit;
import com.oy.oyaicodemother.service.UserService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.reflect.MethodSignature;
import org.redisson.api.RRateLimiter;
import org.redisson.api.RateIntervalUnit;
import org.redisson.api.RateType;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.reflect.Method;
import java.time.Duration;

@Aspect
@Component
@Slf4j
public class RateLimitAspect {
    @Resource
    private RedissonClient redissonClient;
    @Resource
    private UserService userService;

    /**
     * 限流核心逻辑
     *
     * @param joinPoint
     * @param rateLimit
     */
    @Before("@annotation(rateLimit)")
    public void doBefore(JoinPoint joinPoint, RateLimit rateLimit) {
        String key = generateRateLimitKey(joinPoint, rateLimit);
        // 通过客户端从redis获取 redisson 的分布式限流器
        RRateLimiter rateLimiter = redissonClient.getRateLimiter(key);
        rateLimiter.expire(Duration.ofHours(1));// 1小时过期
        // 设置限流规则（只在第一次获取这个限流器时设置，后续获取同一个则跳过），四个参数含义：RateType.OVERALL 表示全局限流，rateLimit.rate() 表示允许的最大请求次数，rateLimit.rateInterval() 表示时间窗口，RateIntervalUnit.SECONDS 表示时间单位为秒
        rateLimiter.trySetRate(RateType.OVERALL, rateLimit.rate(), rateLimit.rateInterval(), RateIntervalUnit.SECONDS);
        // 从限流器尝试获取 1 个许可，如果获取失败，则抛出异常限流
        if (!rateLimiter.tryAcquire(1)) {
            throw new BusinessException(ErrorCode.TOO_MANY_REQUEST, rateLimit.message());
        }
    }


    /**
     * 生成限流key
     *
     * @param point
     * @param rateLimit
     * @return
     */
    private String generateRateLimitKey(JoinPoint point, RateLimit rateLimit) {
        StringBuilder keyBuilder = new StringBuilder();
        keyBuilder.append("rate_limit:");
        // 如果注解上写了自定义的前缀，则拼接上变成 rate_limit:自定义前缀:
        if (!rateLimit.key().isEmpty()) {
            keyBuilder.append(rateLimit.key()).append(":");
        }
        // 根据限流类型生成不同的key
        switch (rateLimit.limitType()) {
            case API:
                // 按接口限流，所有请求共享同一个限流器
                MethodSignature signature = (MethodSignature) point.getSignature();//从切点获取方法签名
                Method method = signature.getMethod();//从方法签名获取方法
                keyBuilder.append("api:").append(method.getDeclaringClass().getSimpleName())//获取方法所在的类名
                        .append(".").append(method.getName());//获取方法名。
                break;
            case USER:
                // 按用户限流，每个用户各自独立计算请求次数，互不干扰
                try {
                    ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();//获取当前请求的上下文
                    if (attributes != null) {
                        HttpServletRequest request = attributes.getRequest();//获取当前请求
                        User loginUser = userService.getLoginUser(request);//从当前请求中获取登录用户
                        keyBuilder.append("user:").append(loginUser.getId());//将登录用户ID拼接成key
                    } else {
                        // 无法获取请求上下文，使用IP限流
                        keyBuilder.append("ip:").append(getClientIP());
                    }
                } catch (BusinessException e) {
                    // 未登录用户使用IP限流
                    keyBuilder.append("ip:").append(getClientIP());
                }
                break;
            case IP:
                // 按IP限流，同一个IP的请求，使用同一个限流器，无论是否登录
                keyBuilder.append("ip:").append(getClientIP());
                break;
            default:
                throw new BusinessException(ErrorCode.SYSTEM_ERROR, "不支持的限流类型");
        }
        return keyBuilder.toString();
    }

    /**
     * 获取客户端ip
     *
     * @return
     */
    private String getClientIP() {
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();//获取当前请求的上下文
        if (attributes == null) {
            return "unknown";//如果获取不到请求上下文，则返回unknown
        }
        HttpServletRequest request = attributes.getRequest();//获取当前请求
        String ip = request.getHeader("X-Forwarded-For");//获取请求头中的X-Forwarded-For，因为有可能通过代理服务器访问，代理服务器会将真实的ip写在这里
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("X-Real-IP");//获取请求头中的X-Real-IP，代理服务器常用的另一种传递ip的方式
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();//直接连接的 IP（没有代理时才是真实 IP）
        }
        // 处理多级代理的情况，因为有可能通过多级代理访问
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();//取第一个ip，并去掉首尾空格
        }
        return ip != null ? ip : "unknown";//如果ip为空，则返回unknown
    }


}
