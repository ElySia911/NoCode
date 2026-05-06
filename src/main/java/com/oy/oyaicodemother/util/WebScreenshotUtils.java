package com.oy.oyaicodemother.util;

import cn.hutool.core.img.ImgUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import com.oy.oyaicodemother.exception.BusinessException;
import com.oy.oyaicodemother.exception.ErrorCode;
import io.github.bonigarcia.wdm.WebDriverManager;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.WebDriverWait;


import java.io.File;
import java.time.Duration;
import java.util.UUID;

@Slf4j

public class WebScreenshotUtils {

    private static final WebDriver webDriver;

    // 静态代码块里初始化驱动，确保整个生命周期只初始化一次
    static {
        final int DEFAULT_WIDTH = 1600;
        final int DEFAULT_HEIGHT = 900;
        webDriver = initChromeDriver(DEFAULT_WIDTH, DEFAULT_HEIGHT);
    }


    /**
     * 退出时执行这个方法进行销毁
     */
    @PreDestroy
    public void destroy() {
        webDriver.quit();
    }


    /**
     * 生成保存网页截图
     *
     * @param webUrl 要截图的url
     * @return 压缩后的截图文件路径，失败返回null
     */
    public static String saveWebPageScreenshot(String webUrl) {
        // 非空校验
        if (StrUtil.isBlank(webUrl)) {
            log.error("网页截图失败，url为空");
            return null;
        }
        try {
            //创建临时目录，格式为：/tmp/screenshots/随机8位UUID
            String rootPath = System.getProperty("user.dir") + "/tmp/screenshots/" + UUID.randomUUID().toString().substring(0, 8);
            FileUtil.mkdir(rootPath);
            // 图片后缀
            final String IMAGE_SUFFIX = ".png";
            // 原始图片保存路径，格式为：/tmp/screenshots/随机8位UUID/随机5位数字.png
            String imageSavePath = rootPath + File.separator + RandomUtil.randomNumbers(5) + IMAGE_SUFFIX;
            //访问网页
            webDriver.get(webUrl);
            //等待页面加载
            waitForPageLoad(webDriver);
            //截图
            byte[] screenshotBytes = ((TakesScreenshot) webDriver).getScreenshotAs(OutputType.BYTES);
            //保存原始图片
            saveImage(screenshotBytes, imageSavePath);
            log.info("原始截图保存到成功：{}", imageSavePath);
            //压缩图片
            final String COMPRESS_IMAGE_SUFFIX = "_compress.jpg";
            String compressImagePath = rootPath + File.separator + RandomUtil.randomNumbers(5) + COMPRESS_IMAGE_SUFFIX;
            compressImage(imageSavePath, compressImagePath);
            log.info("压缩图片保存成功：{}", compressImagePath);
            //删除原始图片
            FileUtil.del(imageSavePath);
            return compressImagePath;//把压缩后的图片返回出去
        } catch (Exception e) {
            log.error("网页截图失败，{}", webUrl, e);
            return null;
        }
    }

    //-----------------------------------------------------------------------------------------------------------------------------------------

    /**
     * 初始化 Chrome 浏览器驱动，样板代码
     */
    private static WebDriver initChromeDriver(int width, int height) {
        try {
            // 自动管理 ChromeDriver，下载与当前 Chrome 版本匹配的驱动
            WebDriverManager.chromedriver().setup();
            // 配置 Chrome 选项
            ChromeOptions options = new ChromeOptions();
            // 无头模式
            options.addArguments("--headless");
            // 禁用GPU（在某些环境下避免问题）
            options.addArguments("--disable-gpu");
            // 禁用沙盒模式（Docker环境需要）
            options.addArguments("--no-sandbox");
            // 禁用开发者shm使用
            options.addArguments("--disable-dev-shm-usage");
            // 设置窗口大小
            options.addArguments(String.format("--window-size=%d,%d", width, height));
            // 禁用扩展
            options.addArguments("--disable-extensions");
            // 设置用户代理
            options.addArguments("--user-agent=Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/91.0.4472.124 Safari/537.36");
            // 创建驱动
            WebDriver driver = new ChromeDriver(options);
            // 设置页面加载超时
            driver.manage().timeouts().pageLoadTimeout(Duration.ofSeconds(30));
            // 设置隐式等待
            driver.manage().timeouts().implicitlyWait(Duration.ofSeconds(10));
            return driver;
        } catch (Exception e) {
            log.error("初始化 Chrome 浏览器失败", e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "初始化 Chrome 浏览器失败");
        }
    }


    /**
     * 保存图片到文件
     *
     * @param imageBytes
     * @param imagePath
     */
    private static void saveImage(byte[] imageBytes, String imagePath) {
        try {
            FileUtil.writeBytes(imageBytes, imagePath);
        } catch (Exception e) {
            log.error("保存图片失败：{}", imagePath, e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "保存图片失败");
        }
    }


    /**
     * 压缩图片
     *
     * @param originImagePath
     * @param compressedImagePath
     */
    private static void compressImage(String originImagePath, String compressedImagePath) {
        final float COMPRESSION_QUALITY = 0.3f;//压缩图片质量（0.1 = 10% 质量）
        try {
            // Hutool提供的压缩图片方法（源图片文件，目标图片文件，压缩质量）
            ImgUtil.compress(
                    FileUtil.file(originImagePath),
                    FileUtil.file(compressedImagePath),
                    COMPRESSION_QUALITY
            );
        } catch (Exception e) {
            log.error("压缩图片失败：{} -> {}", originImagePath, compressedImagePath, e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "压缩图片失败");
        }
    }


    /**
     * 等待页面加载完成
     *
     * @param webDriver
     */
    private static void waitForPageLoad(WebDriver webDriver) {
        try {
            // Selenium提供的等待类，传入webDriver实例+最长等待10秒
            WebDriverWait wait = new WebDriverWait(webDriver, Duration.ofSeconds(10));
            // driver本身是WebDriver类型，不能直接执行js，强转后才能执行，因为ChromeDriver实现了JavascriptExecutor和WebDriver接口
            wait.until(driver ->
                    //在浏览器内执行一段js，document.readyState 是浏览器内置属性，返回页面当前的加载状态，如果状态是complete，则表示页面加载完成
                    ((JavascriptExecutor) driver).executeScript("return document.readyState")
                            .equals("complete")
            );
            // 额外等待2秒，即使readyState=complete，页面上的内容如懒加载图、动画可能还没渲染完
            Thread.sleep(2000);
            log.info("页面加载完成");
        } catch (Exception e) {
            log.error("等待页面加载时出现异常，继续执行截图", e);
        }
    }
}
