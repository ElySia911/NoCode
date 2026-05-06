package com.oy.oyaicodemother.controller;

import com.oy.oyaicodemother.constant.AppConstant;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.HandlerMapping;

import java.io.File;

/**
 * 静态资源访问，将本地的代码文件，通过HTTP接口对外暴露，让用户可以在浏览器预览生成的Web应用
 */
@RestController
@RequestMapping("/static")
public class StaticResourceController {

    //代码文件根目录（用于浏览）
    private static final String PREVIEW_ROOT_DIR = AppConstant.CODE_OUTPUT_ROOT_DIR;

    /**
     * 提供静态资源访问，支持目录重定向
     * 访问格式：http://localhost:8123/api/static/{deployKey}[/{fileName}]
     */
    @GetMapping("/{deployKey}/**")
    public ResponseEntity<Resource> serveStaticResource(@PathVariable String deployKey, HttpServletRequest request) {
        try {
            // 获取资源路径
            String resourcePath = (String) request.getAttribute(HandlerMapping.PATH_WITHIN_HANDLER_MAPPING_ATTRIBUTE);  //获取用户完整的请求路径，例如：/static/123/index.html
            resourcePath = resourcePath.substring(("/static/" + deployKey).length());   // 去掉/static/123，只剩下/index.html，就是在提取用户想要哪个文件

            //如果为空，就代表用户访问的是 /static/123 这个目录，没有指定具体的文件，因为正常来说，如果指定了具体文件，执行完上一句代码，resourcePath剩个文件名，不可能为空
            if (resourcePath.isEmpty()) {
                HttpHeaders headers = new HttpHeaders();
                headers.add("Location", request.getRequestURI() + "/");//将原始请求URI加上"/",设置给响应头的Location字段，让浏览器重定向到这个路径
                return new ResponseEntity<>(headers, HttpStatus.MOVED_PERMANENTLY);//返回响应头，并设置状态码为301，表示永久重定向（重定向之后会再次请求这个接口，然后去到第44行）
            }
            // 如果resourcePath为“/”，代表用户访问的是 /static/123/ 这个目录，因为执行了截断之后，剩下"/"，则默认返回 index.html
            if (resourcePath.equals("/")) {
                resourcePath = "/index.html";
            }
            // 构建文件路径：根目录/部署key/文件名
            String filePath = PREVIEW_ROOT_DIR + "/" + deployKey + resourcePath;
            File file = new File(filePath);
            // 检查文件是否存在，如果找不到，就返回 404
            if (!file.exists()) {
                return ResponseEntity.notFound().build();
            }
            // 返回文件资源
            Resource resource = new FileSystemResource(file);
            return ResponseEntity.ok()
                    .header("Content-Type", getContentTypeWithCharset(filePath))//告诉浏览器返回的文件类型和字符编码
                    .body(resource);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * 根据文件扩展名返回带字符编码的 Content-Type
     */
    private String getContentTypeWithCharset(String filePath) {
        if (filePath.endsWith(".html")) return "text/html; charset=UTF-8";
        if (filePath.endsWith(".css")) return "text/css; charset=UTF-8";
        if (filePath.endsWith(".js")) return "application/javascript; charset=UTF-8";
        if (filePath.endsWith(".png")) return "image/png";
        if (filePath.endsWith(".jpg")) return "image/jpeg";
        return "application/octet-stream";
    }
}


//------------------------------完整流程------------------------------------
/*
浏览器访问 /api/static/abc123

        → 301 重定向到/api/static/abc123/

        浏览器访问 /api/static/abc123/

        → resourcePath = "/"

        → 返回 index.html

        两次请求，同一个接口，第一次触发重定向，第二次才真正返回文件。
 */