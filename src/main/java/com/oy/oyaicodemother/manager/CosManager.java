package com.oy.oyaicodemother.manager;

import com.oy.oyaicodemother.config.CosClientConfig;
import com.qcloud.cos.COSClient;
import com.qcloud.cos.model.PutObjectRequest;
import com.qcloud.cos.model.PutObjectResult;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.File;

/**
 * COS对象存储管理器，负责和COS对象存储进行交互，提供上传功能，不包含特殊的业务逻辑
 */
@Component
@Slf4j
public class CosManager {

    @Resource
    private CosClientConfig cosClientConfig;

    @Resource
    private COSClient cosClient;

    /**
     * 上传对象
     *
     * @param key  唯一键
     * @param file 文件
     * @return 上传对象结果
     */
    public PutObjectResult putObject(String key, File file) {
        PutObjectRequest putObjectRequest = new PutObjectRequest(cosClientConfig.getBucket(), key, file);
        return cosClient.putObject(putObjectRequest);
    }


    /**
     * 上传文件到COS并返回访问URL
     *
     * @param key  键
     * @param file 要上传的文件
     * @return 文件访问的URL，失败返回null
     */
    public String uploadFile(String key, File file) {
        PutObjectResult result = putObject(key, file);
        if (result != null) {
            //构建URL
            String url = String.format("%s%s", cosClientConfig.getHost(), key);
            log.info("文件上传成功：{} -> {}", file.getName(), url);
            return url;
        } else {
            log.error("文件上传失败，返回结果为空");
            return null;
        }
    }

}
