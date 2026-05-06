package com.oy.oyaicodemother.service;

/**
 * 截图服务
 */
public interface ScreenshotService {
    /**
     * 截图并上传，得到可访问地址
     *
     * @param webUrl 网址
     * @return
     */
    String generateAndUploadScreenshot(String webUrl);
}
