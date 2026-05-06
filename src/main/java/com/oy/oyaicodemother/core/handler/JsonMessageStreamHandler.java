package com.oy.oyaicodemother.core.handler;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.oy.oyaicodemother.ai.model.message.*;
import com.oy.oyaicodemother.ai.tools.BaseTool;
import com.oy.oyaicodemother.ai.tools.ToolManager;
import com.oy.oyaicodemother.constant.AppConstant;
import com.oy.oyaicodemother.core.builder.VueProjectBuilder;
import com.oy.oyaicodemother.model.entity.User;
import com.oy.oyaicodemother.model.enums.ChatHistoryMessageTypeEnum;
import com.oy.oyaicodemother.service.ChatHistoryService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.HashSet;
import java.util.Set;

/**
 * Vue 项目（VUE_PROJECT）的流式响应处理器。
 * 上游发来的是「一条一条的 JSON 字符串」，这里负责：
 * 1. 拆成「AI 正文 / 工具请求 / 工具已执行」三类，转成用户能看的纯文本；
 * 2. 把需要留档的内容拼进字符串，流结束后再写入聊天记录。
 */
@Slf4j
@Component
public class JsonMessageStreamHandler {

//    @Resource
//    private VueProjectBuilder vueProjectBuilder;
    @Resource
    private ToolManager toolManager;

    /**
     * 处理 门面返回的有关Vue的每一条Flux流（每条流包含一个JSON字符串）
     * 解析 JSON 消息并重组为完整的响应格式（流式内容怎么展示给用户 + 怎么写入聊天历史）
     *
     * @param originFlux         原始流（一条条JSON字符串）
     * @param chatHistoryService 聊天历史服务
     * @param appId              应用ID
     * @param loginUser          登录用户
     * @return 发给前端的流：每条是纯文本片段，不再是JSON包装
     */
    public Flux<String> handle(Flux<String> originFlux,
                               ChatHistoryService chatHistoryService,
                               long appId, User loginUser) {
        // 收集数据用于生成后端记忆格式
        StringBuilder chatHistoryStringBuilder = new StringBuilder();
        // 同一次工具调用的 tool_request 会随参数流式生成而重复多条，用 id 去重，只让前端看到一次「选工具」提示
        Set<String> seenToolIds = new HashSet<>();
        return originFlux
                .map(chunk -> {
                    // 每来一条 JSON，就解析并转成「要推给前端的字符串」；
                    return handleJsonMessageChunk(chunk, chatHistoryStringBuilder, seenToolIds);
                })
                .filter(StrUtil::isNotEmpty) // 去掉空串：例如被去重掉的重复 tool_request，不再往前端发
                .doOnComplete(() -> {
                    // 流式响应完成后，此时所有文件都已经写完了，添加 AI 消息到对话历史
                    String aiResponse = chatHistoryStringBuilder.toString();
                    chatHistoryService.addChatMessage(appId, aiResponse, ChatHistoryMessageTypeEnum.AI.getValue(), loginUser.getId());
                    //异步构建Vue项目
//                    String projectPath = AppConstant.CODE_OUTPUT_ROOT_DIR + "/vue_project_" + appId;
//                    vueProjectBuilder.buildProjectAsync(projectPath);
                })
                .doOnError(error -> {
                    // 如果AI回复失败，也要记录错误消息
                    String errorMessage = "AI回复失败: " + error.getMessage();
                    chatHistoryService.addChatMessage(appId, errorMessage, ChatHistoryMessageTypeEnum.AI.getValue(), loginUser.getId());
                });
    }

    /**
     * 处理流里的「一条」JSON。
     */
    private String handleJsonMessageChunk(String chunk, StringBuilder chatHistoryStringBuilder, Set<String> seenToolIds) {
        // 1.先反序列化出type字段，然后根据枚举得到具体的typeEnum
        StreamMessage streamMessage = JSONUtil.toBean(chunk, StreamMessage.class);
        StreamMessageTypeEnum typeEnum = StreamMessageTypeEnum.getEnumByValue(streamMessage.getType());
        // 2.根据typeEnum处理不同的消息
        switch (typeEnum) {
            // AI 响应，反序列化出data字段的值，然后把这个值拼接起来以供流结束后持久化，同时把这个值原样return给前端（此时return的是文本）
            case AI_RESPONSE -> {
                AiResponseMessage aiMessage = JSONUtil.toBean(chunk, AiResponseMessage.class);
                String data = aiMessage.getData();
                // 直接拼接响应
                chatHistoryStringBuilder.append(data);
                return data;
            }
            // 工具请求，反序列化出id字段，判断是否是第一次调用这个工具
            case TOOL_REQUEST -> { //TOOL_REQUEST 会因为 AI 分多片生成同一个工具调用的参数而被触发多次（因为 arguments 是流式生成的），但前端只需要知道"AI 开始调用某个工具"这一件事，所以用 seenToolIds 做了去重，只在首次出现时推送提示，后续分片全部过滤掉。
                ToolRequestMessage toolRequestMessage = JSONUtil.toBean(chunk, ToolRequestMessage.class);
                String toolId = toolRequestMessage.getId();
                String toolName = toolRequestMessage.getName();
                // 检查是否是第一次看到这个工具 ID
                if (toolId != null && !seenToolIds.contains(toolId)) {
                    // 第一次调用这个工具，记录 ID 并完整返回工具信息
                    seenToolIds.add(toolId);
                    // 根据工具名称获取工具实例
                    BaseTool tool = toolManager.getTool(toolName);
                    // 返回格式化的工具调用信息，例：[选择工具🔧] 写入文件
                    return tool.generateToolRequestResponse();
                } else {
                    // 不是第一次调用这个工具，直接返回空
                    return "";
                }
            }

            case TOOL_EXECUTED -> {
                ToolExecutedMessage toolExecutedMessage = JSONUtil.toBean(chunk, ToolExecutedMessage.class);//把chunk（JSON字符串）反序列化成对象
                String toolName = toolExecutedMessage.getName();
                JSONObject jsonObject = JSONUtil.parseObj(toolExecutedMessage.getArguments());//取出工具调用参数中的arguments（仍是 JSON 格式的字符串），解析成 JSONObject，便于按键取值

                // 根据工具名称获取工具实例并且生成该工具对应的格式化后的展示文本
                BaseTool tool = toolManager.getTool(toolName);
                String result = tool.generateToolExecutedResult(jsonObject);
                // 在展示文本前后各加空行，避免和前后段落贴在一起，输出前端和要持久化的内容
                String output = String.format("\n\n%s\n\n", result);
                //把本段输出追加到会话历史字符串里，供流结束后持久化
                chatHistoryStringBuilder.append(output);
                return output;
            }
            default -> {
                log.error("不支持的消息类型: {}", typeEnum);
                return "";
            }
        }
    }
}
