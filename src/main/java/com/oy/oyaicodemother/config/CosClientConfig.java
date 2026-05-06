package com.oy.oyaicodemother.config;

import com.qcloud.cos.COSClient;
import com.qcloud.cos.ClientConfig;
import com.qcloud.cos.auth.BasicCOSCredentials;
import com.qcloud.cos.auth.COSCredentials;
import com.qcloud.cos.region.Region;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "cos.client")
@Data
public class CosClientConfig {

    private String host;//域名

    private String secretId;//密钥

    private String secretKey;//密钥

    private String region;//区域

    private String bucket;//桶

    @Bean
    public COSClient cosClient() {
        // 初始化用户身份信息(secretId, secretKey)
        COSCredentials cred = new BasicCOSCredentials(secretId, secretKey);
        // 设置bucket的区域，ClientConfig为配置类
        ClientConfig clientConfig = new ClientConfig(new Region(region));
        // 整合身份凭证和客户端配置，生成COSClient客户端实例，交由Spring容器管理。
        return new COSClient(cred, clientConfig);
    }

}
