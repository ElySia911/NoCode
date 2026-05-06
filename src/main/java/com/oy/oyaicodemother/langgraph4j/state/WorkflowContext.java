package com.oy.oyaicodemother.langgraph4j.state;

import com.oy.oyaicodemother.langgraph4j.model.ImageCollectionPlan;
import com.oy.oyaicodemother.langgraph4j.model.ImageResource;
import com.oy.oyaicodemother.langgraph4j.model.QualityResult;
import com.oy.oyaicodemother.model.enums.CodeGenTypeEnum;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.bsc.langgraph4j.prebuilt.MessagesState;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * 工作流上下文 - 存储所有状态信息
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkflowContext implements Serializable {

    /**
     * WorkflowContext 这个对象在状态（MessagesState）里存的键名就叫 "workflowContext"
     */
    public static final String WORKFLOW_CONTEXT_KEY = "workflowContext";

    /**
     * 当前执行步骤
     */
    private String currentStep;

    /**
     * 用户原始输入的提示词
     */
    private String originalPrompt;

    /**
     * 图片资源字符串，接收AI输出的图片资源信息
     */
    private String imageListStr;

    /**
     * 图片资源列表
     */
    private List<ImageResource> imageList;

    /**
     * 增强后的提示词
     */
    private String enhancedPrompt;

    /**
     * 代码生成类型
     */
    private CodeGenTypeEnum generationType;

    /**
     * 生成的代码目录
     */
    private String generatedCodeDir;

    /**
     * 构建成功的目录
     */
    private String buildResultDir;

    /**
     * 质量检查结果
     */
    private QualityResult qualityResult;

    /**
     * 错误信息
     */
    private String errorMessage;


    /**
     * 图片收集计划
     */
    private ImageCollectionPlan imageCollectionPlan;


    /**
     * 4类图片收集节点的中间结果字段，每一类图片收集节点执行完后，把执行结果的图片列表赋值给对应的字段
     */
    private List<ImageResource> contentImages;
    private List<ImageResource> illustrations;
    private List<ImageResource> diagrams;
    private List<ImageResource> logos;


    @Serial
    private static final long serialVersionUID = 1L;

    // ========== 上下文操作方法 ==========

    /**
     * 从 MessagesState（状态） 中获取 WorkflowContext
     */
    public static WorkflowContext getContext(MessagesState<String> state) {
        // state.data()拿到MessagesState里所有键值对（一整张Map），然后从Map里面找键为WORKFLOW_CONTEXT_KEY的值，返回一个WorkflowContext对象
        return (WorkflowContext) state.data().get(WORKFLOW_CONTEXT_KEY);
    }

    /**
     * 将 WorkflowContext 保存到 MessagesState（状态） 中
     */
    public static Map<String, Object> saveContext(WorkflowContext context) {
        return Map.of(WORKFLOW_CONTEXT_KEY, context);
    }
}
