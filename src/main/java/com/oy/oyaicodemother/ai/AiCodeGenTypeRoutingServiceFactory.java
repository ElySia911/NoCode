package com.oy.oyaicodemother.ai;

import com.oy.oyaicodemother.util.SpringContextUtil;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.service.AiServices;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;

/**
 * AI代码生成类型路由服务工厂
 *
 *
 */
@Slf4j
@Configuration
public class AiCodeGenTypeRoutingServiceFactory {

    /**
     * 创建AI代码生成类型路由服务实例
     */

    public AiCodeGenTypeRoutingService createAiCodeGenTypeRoutingService() {
        // 每次调用都从 Spring 容器中取出一个全新的路由模型实例，用于本次AI代码类型路由服务，第一个参数是Bean的名称（默认是方法名），第二个参数是Bean的类型
        ChatModel routingChatModel = SpringContextUtil.getBean("routingChatModelPrototype", ChatModel.class);
        // 将这个模型和AiCodeGenTypeRoutingService 接口绑定，构建出一个路由服务实例，路由服务实例可以调用这个模型进行路由决策
        return AiServices.builder(AiCodeGenTypeRoutingService.class)
                .chatModel(routingChatModel)
                .build();
    }

    /**
     * 默认提供一个 Bean：启动时，会执行一次这个方法，创建一个AiCodeGenTypeRoutingService实例，并放到Spring容器中，让其他地方可以通过注入来使用这个Bean
     */
    @Bean
    public AiCodeGenTypeRoutingService aiCodeGenTypeRoutingService() {
        return createAiCodeGenTypeRoutingService();
    }
}
