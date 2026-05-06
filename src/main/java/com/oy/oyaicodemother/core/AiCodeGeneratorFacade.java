package com.oy.oyaicodemother.core;

import cn.hutool.json.JSONUtil;
import com.oy.oyaicodemother.ai.AiCodeGeneratorService;
import com.oy.oyaicodemother.ai.AiCodeGeneratorServiceFactory;
import com.oy.oyaicodemother.ai.model.HtmlCodeResult;
import com.oy.oyaicodemother.ai.model.MultiFileCodeResult;
import com.oy.oyaicodemother.ai.model.message.AiResponseMessage;
import com.oy.oyaicodemother.ai.model.message.ToolExecutedMessage;
import com.oy.oyaicodemother.ai.model.message.ToolRequestMessage;
import com.oy.oyaicodemother.constant.AppConstant;
import com.oy.oyaicodemother.core.builder.VueProjectBuilder;
import com.oy.oyaicodemother.core.parser.CodeParserExecutor;
import com.oy.oyaicodemother.core.saver.CodeFileSaverExecutor;
import com.oy.oyaicodemother.exception.BusinessException;
import com.oy.oyaicodemother.exception.ErrorCode;
import com.oy.oyaicodemother.model.enums.CodeGenTypeEnum;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.service.TokenStream;
import dev.langchain4j.service.tool.ToolExecution;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.io.File;

/**
 * 代码生成门面，组合代码生成和保存功能
 */
@Slf4j
@Service
public class AiCodeGeneratorFacade {
    @Resource //注入的是工厂
    private AiCodeGeneratorServiceFactory aiCodeGeneratorServiceFactory;
    @Resource
    private VueProjectBuilder vueProjectBuilder;

    /**
     * 统一入口，根据类型生成并保存代码
     *
     * @param userMessage     用户提示词
     * @param codeGenTypeEnum 生成的类型
     * @param appId           应用ID
     * @return
     */
    public File generateAndSaveCode(String userMessage, CodeGenTypeEnum codeGenTypeEnum, Long appId) {
        if (codeGenTypeEnum == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "生成类型不能为空");
        }
        // 先根据appId从工厂获取对应的AI Service 实例
        AiCodeGeneratorService aiCodeGeneratorService = aiCodeGeneratorServiceFactory.getAiCodeGeneratorService(appId, codeGenTypeEnum);
        switch (codeGenTypeEnum) {
            case HTML -> {
                HtmlCodeResult htmlCodeResult = aiCodeGeneratorService.generateHtmlCode(userMessage);
                return CodeFileSaverExecutor.executeSaver(htmlCodeResult, CodeGenTypeEnum.HTML, appId);
            }
            case MULTI_FILE -> {
                MultiFileCodeResult result = aiCodeGeneratorService.generateMultiFileCode(userMessage);
                return CodeFileSaverExecutor.executeSaver(result, CodeGenTypeEnum.MULTI_FILE, appId);
            }
            default -> {
                String errorMessage = "不支持的生成类型：" + codeGenTypeEnum.getValue();
                throw new BusinessException(ErrorCode.SYSTEM_ERROR, errorMessage);
            }
        }
    }


    //------------------------------------------------------------------------------------------------------------------

    /**
     * 统一入口，根据类型生成并保存代码（流式）
     *
     * @param userMessage     用户提示词
     * @param codeGenTypeEnum 生成的类型
     * @param appId           应用ID
     * @return
     */
    public Flux<String> generateAndSaveCodeStream(String userMessage, CodeGenTypeEnum codeGenTypeEnum, Long appId) {
        if (codeGenTypeEnum == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "生成类型不能为空");
        }
        // 1.根据 应用Id 和 生成类型 从工厂获取对应的AI Service 实例
        AiCodeGeneratorService aiCodeGeneratorService = aiCodeGeneratorServiceFactory.getAiCodeGeneratorService(appId, codeGenTypeEnum);
        // 2.根据类型调用AI Service接口的生成方法，返回一个流式响应，然后调用对应的processXXXStream方法处理流式响应。
        switch (codeGenTypeEnum) {
            case HTML -> {
                Flux<String> codeStream = aiCodeGeneratorService.generateHtmlCodeStream(userMessage);
                return processCodeStream(codeStream, CodeGenTypeEnum.HTML, appId);
            }

            case MULTI_FILE -> {
                Flux<String> codeStream = aiCodeGeneratorService.generateMultiFileCodeStream(userMessage);
                return processCodeStream(codeStream, CodeGenTypeEnum.MULTI_FILE, appId);
            }
            case VUE_PROJECT -> {
                TokenStream tokenStream = aiCodeGeneratorService.generateVueProjectCodeStream(appId, userMessage);
                return processTokenStream(tokenStream, appId);
            }
            default -> {
                String errorMessage = "不支持的生成类型：" + codeGenTypeEnum.getValue();
                throw new BusinessException(ErrorCode.SYSTEM_ERROR, errorMessage);
            }

        }
    }


    /**
     * 处理流式响应的方法（HTML和多文件）
     *
     * @param codeStream      代码流
     * @param codeGenTypeEnum 代码生成类型
     * @param appId           应用ID
     * @return 流式响应
     */
    private Flux<String> processCodeStream(Flux<String> codeStream, CodeGenTypeEnum codeGenTypeEnum, Long appId) {
        StringBuilder codeBuilder = new StringBuilder(); //拼接器
        return codeStream.doOnNext(chunk -> {
                    //监听流中是否有分片，每当流中产生一块chunk数据，就拼接起来
                    codeBuilder.append(chunk);
                })
                .doOnComplete(() -> {//当流式输出结束时，执行try
                    try {
                        String completeCode = codeBuilder.toString(); //将流的内容转字符串
                        //使用代码解析执行器执行解析，将流的内容解析成Java对象
                        Object parsedResult = CodeParserExecutor.executeParser(completeCode, codeGenTypeEnum);
                        //使用代码保存执行器执行保存
                        File savedDir = CodeFileSaverExecutor.executeSaver(parsedResult, codeGenTypeEnum, appId);
                        log.info("保存成功，路径为：" + savedDir.getAbsolutePath());
                    } catch (Exception e) {
                        log.error("保存失败：{}", e.getMessage());
                    }
                });
    }

    /**
     * 处理流式响应的方法（VUE）
     * 将 LangChain4j 的 TokenStream（按事件多次回调）桥接为 Reactor 的 Flux<String>(响应式流)，便于以响应式方式把模型输出、工具调用与执行结果等事件实时推送给前端
     *
     * @param tokenStream 流式对话 TokenStream
     * @param appId       应用ID
     * @return Flux<String> 流式响应，里面每一条String是一段JSON，每触发一次sink，对应下游的解析json就会触发一次
     */
    private Flux<String> processTokenStream(TokenStream tokenStream, Long appId) {
        return Flux.create(sink -> {//sink可以理解为通过这个sink对象往这个Flux流里面塞数据
            tokenStream
                    // 每当收到文字片段时这里就被调用一次，partialResponse是文字内容，包装成AiResponseMessage对象，序列化后，通过sink.next()发送到前端
                    .onPartialResponse((String partialResponse) -> {
                        AiResponseMessage aiResponseMessage = new AiResponseMessage(partialResponse);
                        sink.next(JSONUtil.toJsonStr(aiResponseMessage));
                    })
                    // AI要调用工具时，会 分片流式 生成调用工具所需的JSON数据，所以onPartialToolExecutionRequest会被触发多次向前端推送，toolExecutionRequest记录了直到当前这次分片json的内容
                    .onPartialToolExecutionRequest((index, toolExecutionRequest) -> {
                        ToolRequestMessage toolRequestMessage = new ToolRequestMessage(toolExecutionRequest);
                        sink.next(JSONUtil.toJsonStr(toolRequestMessage));
                    })
                    .onToolExecuted((ToolExecution toolExecution) -> { // 当工具调用完成后会触发一次。例：工具被调用5次，就会触发5次。toolExecution是工具调用的结果，包装成ToolExecutedMessage对象，序列化后，通过sink.next()发送到前端
                        ToolExecutedMessage toolExecutedMessage = new ToolExecutedMessage(toolExecution);
                        sink.next(JSONUtil.toJsonStr(toolExecutedMessage));
                    })
                    .onCompleteResponse((ChatResponse response) -> { //当不再调用工具且对话结束后触发，告诉下游流式结束
                        // 执行 VUE 项目构建
                        String projectPath = AppConstant.CODE_OUTPUT_ROOT_DIR + "/vue_project_" + appId;
                        vueProjectBuilder.buildProject(projectPath);
                        sink.complete();
                    })
                    .onError((Throwable error) -> {
                        error.printStackTrace();
                        sink.error(error);
                    })
                    .start();
        });
    }

}
