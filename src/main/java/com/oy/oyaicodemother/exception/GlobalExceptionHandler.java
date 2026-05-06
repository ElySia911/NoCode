package com.oy.oyaicodemother.exception;

import cn.hutool.json.JSONUtil;
import com.oy.oyaicodemother.common.BaseResponse;
import com.oy.oyaicodemother.common.ResultUtils;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.io.IOException;
import java.util.Map;

@Slf4j
@RestControllerAdvice//通过这个注解实现AOP异常处理，捕获全局异常
@Hidden
//为了防止意料之外异常， 利用AOP切面全局对业务异常和RuntimeException进行捕获，捕获到异常时候，调用统一的方法ResultUtils.error方法返回一个标注的错误响应
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public BaseResponse<?> businessExceptionHandler(BusinessException e) {
        log.error("BusinessException", e);
        // 尝试处理 SSE 请求
        if (handleSseError(e.getCode(), e.getMessage())) {
            return null;
        }
        // 对于普通错误，返回标准 JSON 响应
        return ResultUtils.error(e.getCode(), e.getMessage());
    }

    @ExceptionHandler(RuntimeException.class)
    public BaseResponse<?> runtimeExceptionHandler(RuntimeException e) {
        log.error("RuntimeException", e);
        // 尝试处理 SSE 请求
        if (handleSseError(ErrorCode.SYSTEM_ERROR.getCode(), "系统错误")) {
            return null;
        }
        return ResultUtils.error(ErrorCode.SYSTEM_ERROR, "系统错误");
    }


    /**
     * 处理SSE请求的错误响应
     *
     * @param errorCode    错误码
     * @param errorMessage 错误信息
     * @return true表示是SSE请求并已处理，false表示不是SSE请求
     */
    private boolean handleSseError(int errorCode, String errorMessage) {
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();// 从上下文获取当前请求信息
        // 为null说明不在Http请求环境中，直接返回false，，不是sse请求
        if (attributes == null) {
            return false;
        }
        HttpServletRequest request = attributes.getRequest();
        HttpServletResponse response = attributes.getResponse();
        // 判断是否是SSE请求（通过Accept头或URL路径）
        String accept = request.getHeader("Accept");
        String uri = request.getRequestURI();
        // 满足其一即可：请求头包含 text/event-stream 或 URL包含对应地址
        if ((accept != null && accept.contains("text/event-stream")) ||
                uri.contains("/chat/gen/code")) {
            try {
                // 设置SSE响应头
                response.setContentType("text/event-stream");//告诉浏览器这是SSE流，用SSE方式解析
                response.setCharacterEncoding("UTF-8");
                response.setHeader("Cache-Control", "no-cache");//不缓存
                response.setHeader("Connection", "keep-alive");//保持连接，SSE是长连接
                // 构造错误消息的SSE格式，把错误码和错误信息包装成 Map，转成 JSON 字符串
                Map<String, Object> errorData = Map.of(
                        "error", true,
                        "code", errorCode,
                        "message", errorMessage
                );
                String errorJson = JSONUtil.toJsonStr(errorData);

                // 发送自定义的 business-error 业务错误事件（避免与标准error事件冲突。）
                String sseData = "event: business-error\ndata: " + errorJson + "\n\n";// SSE的响应格式为纯文本，有固定格式，event为事件名可选，data为必选，\n\n是SSE协议规定的消息结束标志，两个换行表示一条消息结束
                response.getWriter().write(sseData);
                response.getWriter().flush();// 立刻把消息推送出去

                // 发送done结束事件，告诉前端流结束了，否则SSE会一直保持连接
                response.getWriter().write("event: done\ndata: {}\n\n");
                response.getWriter().flush();
                // 表示已处理SSE请求
                return true;
            } catch (IOException ioException) {
                log.error("Failed to write SSE error response", ioException);
                // 即使写入失败，也表示这是SSE请求
                return true;
            }
        }
        return false;
    }
}
