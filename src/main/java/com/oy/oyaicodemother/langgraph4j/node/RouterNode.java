package com.oy.oyaicodemother.langgraph4j.node;

import com.oy.oyaicodemother.ai.AiCodeGenTypeRoutingService;
import com.oy.oyaicodemother.langgraph4j.state.WorkflowContext;
import com.oy.oyaicodemother.model.enums.CodeGenTypeEnum;
import com.oy.oyaicodemother.util.SpringContextUtil;
import lombok.extern.slf4j.Slf4j;
import org.bsc.langgraph4j.action.AsyncNodeAction;
import org.bsc.langgraph4j.prebuilt.MessagesState;

import static org.bsc.langgraph4j.action.AsyncNodeAction.node_async;

/**
 * 路由节点的动作
 */
@Slf4j
public class RouterNode {
    public static AsyncNodeAction<MessagesState<String>> create() {
        return node_async(state -> {
            WorkflowContext context = WorkflowContext.getContext(state);
            log.info("执行节点: 智能路由");

            CodeGenTypeEnum generationType;
            try {
                // 通过Spring上下文工具类，获取 AI 路由服务的Bean
                AiCodeGenTypeRoutingService routingService = SpringContextUtil.getBean(AiCodeGenTypeRoutingService.class);
                // 根据用户的原始提示词，让AI来选择代码生成类型（不选择用增强的提示词给AI去选择是因为增强的提示词只是多了一些图片的资源，并不影响AI的判断）
                generationType = routingService.routeCodeGenType(context.getOriginalPrompt());
                log.info("AI路由决策完成，选择类型: {} （{}）", generationType.getValue(), generationType.getText());
            } catch (Exception e) {
                log.error("AI路由决策失败，使用默认HTML类型：{}", e.getMessage());
                generationType = CodeGenTypeEnum.HTML;
            }
            // 更新状态
            context.setCurrentStep("智能路由");
            context.setGenerationType(generationType);
            return WorkflowContext.saveContext(context);
        });
    }
}
