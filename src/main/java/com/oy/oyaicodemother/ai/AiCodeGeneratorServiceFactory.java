package com.oy.oyaicodemother.ai;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.oy.oyaicodemother.ai.guardrail.PromptSafetyInputGuardrail;
import com.oy.oyaicodemother.ai.guardrail.RetryOutputGuardrail;
import com.oy.oyaicodemother.ai.tools.*;
import com.oy.oyaicodemother.exception.BusinessException;
import com.oy.oyaicodemother.exception.ErrorCode;
import com.oy.oyaicodemother.model.enums.CodeGenTypeEnum;
import com.oy.oyaicodemother.service.ChatHistoryService;
import com.oy.oyaicodemother.util.SpringContextUtil;
import dev.langchain4j.community.store.memory.chat.redis.RedisChatMemoryStore;
import dev.langchain4j.data.message.ToolExecutionResultMessage;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.service.AiServices;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * AI服务（AiCodeGeneratorService）创建工厂
 */
@Slf4j
@Configuration
public class AiCodeGeneratorServiceFactory {

    @Resource(name = "openAiChatModel") // 注入的是框架里自带的Bean，并不是路由配置的Bean
    private ChatModel chatModel;

    @Resource
    private RedisChatMemoryStore redisChatMemoryStore;//redis配置

    @Resource
    private ChatHistoryService chatHistoryService;
    @Resource
    private ToolManager toolManager;

    /**
     * AI 服务实例的缓存，key 类型是 String，value 类型是 AiCodeGeneratorService
     * 缓存策略：
     * - 最大缓存 1000 个AI服务实例
     * - 实例被写入缓存后，超过 30 分钟无论有没有被使用都会过期删除
     * - 实例最后一次被访问后，超过 10 分钟没再被访问就过期删除
     * - removalListener(...)：监听器，当某个缓存条目被移除时触发
     */
    private final Cache<String, AiCodeGeneratorService> serviceCache = Caffeine.newBuilder()
            .maximumSize(1000)
            .expireAfterWrite(Duration.ofMinutes(30))
            .expireAfterAccess(Duration.ofMinutes(10))
            .removalListener((key, value, cause) -> {
                log.debug("AI 服务实例被移除，缓存键: {}, 原因: {}", key, cause);
            })
            .build();


    /**
     * 获取AI服务实例（兼容老逻辑）
     *
     * @param appId 应用ID
     * @return
     */
    public AiCodeGeneratorService getAiCodeGeneratorService(long appId) {
        return getAiCodeGeneratorService(appId, CodeGenTypeEnum.HTML);//默认给他设置为HTML类型
    }

    /**
     * 获取 AI 服务实例
     *
     * @param appId           应用ID
     * @param codeGenTypeEnum 生成类型
     * @return
     */
    public AiCodeGeneratorService getAiCodeGeneratorService(long appId, CodeGenTypeEnum codeGenTypeEnum) {
        //构建Caffeine的缓存键，格式：appId_codeGenTypeEnum
        String cacheKey = buildCacheKey(appId, codeGenTypeEnum);
        //从本地缓存中查找这个AI服务实例，若没有，则创建并存入本地缓存
        return serviceCache.get(cacheKey, key -> createAiCodeGeneratorService(appId, codeGenTypeEnum));
    }

    /**
     * 创建新的 AI服务 实例
     *
     * @param appId           应用ID
     * @param codeGenTypeEnum 生成类型
     * @return
     */
    private AiCodeGeneratorService createAiCodeGeneratorService(long appId, CodeGenTypeEnum codeGenTypeEnum) {
        log.info("为 appId: {} 创建新的 AI 服务实例", appId);
        // 1.创建 chatMemory，和appId绑定。
        MessageWindowChatMemory chatMemory = MessageWindowChatMemory
                .builder()
                .id(appId) //这个appId作为Redis中的key，Redis负责存储该应用的对话记忆（聊天记录）
                .chatMemoryStore(redisChatMemoryStore) //指定存储方式为Redis
                .maxMessages(50) //对话记忆最大50条消息
                .build();
        // 2.从数据库中加载聊天记录到对话记忆中（加载到Redis中）
        chatHistoryService.loadChatHistoryToMemory(appId, chatMemory, 20);
        // 3.根据生成类型创建不同配置的AI服务实例
        return switch (codeGenTypeEnum) {

            //VUE类型，使用推理流式聊天模型，以及工具调用
            case VUE_PROJECT -> {
                // 每次调用都从 Spring 容器中取出一个全新的推理流式模型实例，用于本次 VUE 项目代码生成，第一个参数是Bean的名称（默认是方法名），第二个参数是Bean的类型
                StreamingChatModel reasoningStreamingChatModel = SpringContextUtil.getBean("reasoningStreamingChatModelPrototype", StreamingChatModel.class);
                yield AiServices.builder(AiCodeGeneratorService.class)
                        .chatModel(chatModel)
                        .streamingChatModel(reasoningStreamingChatModel)
                        .chatMemoryProvider(memoryId -> chatMemory) //将AI服务实例和对话记忆绑定。每次对话时，去这个chatMemory里读取历史记录；对话结束后，把新消息通过chatMemory写回进Redis。
                        .tools(toolManager.getAllTools()) //将工具和AI服务实例绑定，告诉模型有哪些工具可以调用
                        .hallucinatedToolNameStrategy(toolExecutionRequest -> //防止模型发生幻觉调用不存在的工具
                                ToolExecutionResultMessage.from(toolExecutionRequest, "Error:there is no tool called" + toolExecutionRequest.name()))
                        .inputGuardrails(new PromptSafetyInputGuardrail()) // 使用输入护轨
                        //.outputGuardrails(new RetryOutputGuardrail()) // 使用输出护轨（为了流式输出，暂时不用输出护轨）
                        .build();
            }

            //HTML和多文件生成类型，使用流式对话模型
            case HTML, MULTI_FILE -> {
                // 每次调用都从 Spring 容器中取出一个全新的流式模型实例，用于本次 HTML/多文件代码生成，第一个参数是Bean的名称（默认是方法名），第二个参数是Bean的类型
                StreamingChatModel openAiStreamingChatModel = SpringContextUtil.getBean("streamingChatModelPrototype", StreamingChatModel.class);
                yield AiServices.builder(AiCodeGeneratorService.class)
                        .chatModel(chatModel)
                        .streamingChatModel(openAiStreamingChatModel)
                        .chatMemory(chatMemory)//创建AI服务实例时与对话记忆绑定，即告诉AI服务实例，去这里面找对话记忆（聊天记录）
                        .inputGuardrails(new PromptSafetyInputGuardrail()) // 使用输入护轨
                        //.outputGuardrails(new RetryOutputGuardrail()) // 使用输出护轨（为了流式输出，暂时不用输出护轨）

                        .build();
            }
            default ->
                    throw new BusinessException(ErrorCode.SYSTEM_ERROR, "不支持的代码生成类型：" + codeGenTypeEnum.getValue());
        };
    }


    /**
     * 构造缓存键
     *
     * @param appId
     * @param codeGenTypeEnum
     * @return
     */
    private String buildCacheKey(long appId, CodeGenTypeEnum codeGenTypeEnum) {
        return appId + "_" + codeGenTypeEnum.getValue();
    }

    //------------------------------------------------下面不用管---------------------------------------------------

    /**
     * 创建一个AI服务，利用langchain4j的AI Services特性，将接口和AI模型关联起来
     * 只需要写一个接口，langchain4j会自动生成实现类
     *
     * @return
     */
    @Bean
    public AiCodeGeneratorService aiCodeGeneratorService() {
        return getAiCodeGeneratorService(0);
    }


}


/*

用户发消息
    │
    ▼
从 Caffeine 取出 appId 对应的 AiCodeGeneratorService 实例（Java对象）
    │
    ▼
调用该实例的方法时，内部从 Redis 读取 appId 对应的对话记忆（聊天记录）
    │
    ▼
将历史消息 + 本次用户消息 一起发给大模型
    │
    ▼
AI 回复后，将新消息写回 Redis

redis存对话记忆，方便持久化，减少数据库压力
caffeine存AI服务实例，方便快速获取，减少实例创建和销毁的开销，因为目前我的代码是一个appId一个AI服务实例

*/