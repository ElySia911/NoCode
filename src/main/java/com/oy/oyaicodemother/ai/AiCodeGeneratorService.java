package com.oy.oyaicodemother.ai;

import com.oy.oyaicodemother.ai.model.HtmlCodeResult;
import com.oy.oyaicodemother.ai.model.MultiFileCodeResult;
import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.TokenStream;
import dev.langchain4j.service.UserMessage;
import reactor.core.publisher.Flux;

/**
 * AI代码生成服务接口。使用了langchain4j的特性：AI Services
 * 只需要定义一个接口，langchain4j会自动生成实现类，把接口方法的调用转换成与AI模型的对象
 * 不需要写任何的http请求或处理AI的响应
 */
public interface AiCodeGeneratorService {

    /**
     * 结构化生成HTML代码
     *
     * @param userMessage 用户提示词
     * @return AI的输出结果
     */
    @SystemMessage(fromResource = "prompt/codegen-html-system-prompt.txt")
    HtmlCodeResult generateHtmlCode(String userMessage);

    /**
     * 结构化生成多文件代码
     *
     * @param userMessage 用户提示词
     * @return AI的输出结果
     */
    @SystemMessage(fromResource = "prompt/codegen-multi-file-system-prompt.txt")
    MultiFileCodeResult generateMultiFileCode(String userMessage);


    /**
     * 流式生成HTML代码
     *
     * @param userMessage 用户提示词
     * @return
     */
    @SystemMessage(fromResource = "prompt/codegen-html-system-prompt.txt")
    Flux<String> generateHtmlCodeStream(String userMessage);

    /**
     * 流式生成多文件代码
     *
     * @param userMessage 用户提示词
     * @return
     */
    @SystemMessage(fromResource = "prompt/codegen-multi-file-system-prompt.txt")
    Flux<String> generateMultiFileCodeStream(String userMessage);


    /**
     * 流式生成VUE项目代码
     *
     * @param userMessage 用户提示词
     * @return
     */
    @SystemMessage(fromResource = "prompt/codegen-vue-project-system-prompt.txt")
    TokenStream generateVueProjectCodeStream(@MemoryId long appId, @UserMessage String userMessage);
    /*  @MemoryId注解可以理解为将这个参数值交给框架管理，当模型调用工具时，框架会把这个值赋予工具中被@ToolMemoryId标记的参数
    *   方法参数上有 @MemoryId 注解，这个注解要求 AI 服务实例必须是用 chatMemoryProvider 方式配置的，即工厂类的第111行
    * */
}
