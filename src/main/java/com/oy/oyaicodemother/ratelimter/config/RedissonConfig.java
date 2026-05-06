package com.oy.oyaicodemother.ratelimter.config;

import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.config.Config;
import org.redisson.config.SingleServerConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 *  Redisson 客户端配置，读取 Redis 相关配置并初始化 Redisson 客户端 Bean
 */
@Configuration
public class RedissonConfig {

    // 配置文件中获取redis的配置
    @Value("${spring.data.redis.host}")
    private String redisHost;

    @Value("${spring.data.redis.port}")
    private Integer redisPort;

    @Value("${spring.data.redis.password}")
    private String redisPassword;

    @Value("${spring.data.redis.database}")
    private Integer redisDatabase;

    @Bean
    public RedissonClient redissonClient() {
        Config config = new Config();
        String address = "redis://" + redisHost + ":" + redisPort;
        SingleServerConfig singleServerConfig = config.useSingleServer() // 使用单机模式
                .setAddress(address)
                .setDatabase(redisDatabase)
                .setConnectionMinimumIdleSize(1) // 连接池最少有1个空闲连接
                .setConnectionPoolSize(10) // 连接池最多有10个连接
                .setIdleConnectionTimeout(30000) // 连接空闲30秒后关闭
                .setConnectTimeout(5000) // 连接超时5秒
                .setTimeout(3000) // 操作超时3秒
                .setRetryAttempts(3) // 重试3次
                .setRetryInterval(1500); // 重试间隔1.5秒
        // 如果有密码则设置密码
        if (redisPassword != null && !redisPassword.isEmpty()) {
            singleServerConfig.setPassword(redisPassword);
        }
        return Redisson.create(config);
    }
}
