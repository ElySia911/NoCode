package com.oy.oyaicodemother.langgraph4j.node;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.StrUtil;
import com.oy.oyaicodemother.langgraph4j.ai.CodeQualityCheckService;
import com.oy.oyaicodemother.langgraph4j.model.QualityResult;
import com.oy.oyaicodemother.langgraph4j.state.WorkflowContext;
import com.oy.oyaicodemother.util.SpringContextUtil;
import lombok.extern.slf4j.Slf4j;
import org.bsc.langgraph4j.action.AsyncNodeAction;
import org.bsc.langgraph4j.prebuilt.MessagesState;

import java.io.File;
import java.util.Arrays;
import java.util.List;

import static org.bsc.langgraph4j.action.AsyncNodeAction.node_async;

/**
 * 代码质量检查节点
 */
@Slf4j
public class CodeQualityCheckNode {

    public static AsyncNodeAction<MessagesState<String>> create() {
        // 创建代码质量检查节点的动作对象
        return node_async(state -> {
            WorkflowContext context = WorkflowContext.getContext(state);
            log.info("执行节点: 代码质量检查");
            String generatedCodeDir = context.getGeneratedCodeDir(); // 获取生成的代码存放目录
            QualityResult qualityResult;
            try {
                // 1. 读取目录下所有文件并拼接代码文件内容
                String codeContent = readAndConcatenateCodeFiles(generatedCodeDir);
                 // 判断拼接出来的内容是否为空，如果为空，构建一个不通过的结果
                if (StrUtil.isBlank(codeContent)) {
                    log.warn("未找到可检查的代码文件");
                    qualityResult = QualityResult.builder()
                            .isValid(false)
                            .errors(List.of("未找到可检查的代码文件"))
                            .suggestions(List.of("请确保代码生成成功"))
                            .build();
                } else {
                    // 2. 不为空，则通过Spring上下文工具类，获取代码质量检查服务的Bean，交给 AI 进行代码质量检查
                    CodeQualityCheckService qualityCheckService = SpringContextUtil.getBean(CodeQualityCheckService.class);
                    qualityResult = qualityCheckService.checkCodeQuality(codeContent);
                    log.info("代码质量检查完成 - 是否通过: {}", qualityResult.getIsValid());
                }
            } catch (Exception e) {
                // 如果过程抛异常，把isValid设为true，视为通过，继续下一步，不卡住流程，因为有可能 AI 生成的代码并没有错，只是在这一步让 AI 进行质量检查时出错了
                log.error("代码质量检查异常: {}", e.getMessage(), e);
                qualityResult = QualityResult.builder()
                        .isValid(true) // 异常直接跳到下一个步骤
                        .build();
            }
            // 3. 更新状态
            context.setCurrentStep("代码质量检查");
            context.setQualityResult(qualityResult);
            return WorkflowContext.saveContext(context);
        });
    }

    /*------------------------------------------------------------------------------------------------------------------*/

    /**
     * 需要检查的文件扩展名
     */
    private static final List<String> CODE_EXTENSIONS = Arrays.asList(
            ".html", ".htm", ".css", ".js", ".json", ".vue", ".ts", ".jsx", ".tsx"
    );

    /**
     * 遍历代码目录，把所有代码文件拼成一大段 Markdown 格式的字符串
     */
    private static String readAndConcatenateCodeFiles(String codeDir) {
        if (StrUtil.isBlank(codeDir)) {
            return "";
        }
        // 判断File指向的目录是否存在
        File directory = new File(codeDir);
        if (!directory.exists() || !directory.isDirectory()) {
            log.error("代码目录不存在或不是目录: {}", codeDir);
            return "";
        }
        StringBuilder codeContent = new StringBuilder();
        codeContent.append("# 项目文件结构和代码内容\n\n");
        // 使用 Hutool 的 walkFiles 方法遍历目录下所有文件，第二个参数是一个Lambda，表示每遍历到一个文件就执行一次
        FileUtil.walkFiles(directory, file -> {
            // 过滤条件：跳过隐藏文件、特定目录下的文件、非代码文件
            if (shouldSkipFile(file, directory)) {
                return;
            }
            if (isCodeFile(file)) {
                String relativePath = FileUtil.subPath(directory.getAbsolutePath(), file.getAbsolutePath()); // 获取文件相对于目录的相对路径
                codeContent.append("## 文件: ").append(relativePath).append("\n\n"); // 拼接内容，类似： ## 文件：css/style.css\n\n (Markdown格式)
                String fileContent = FileUtil.readUtf8String(file);// 读取文件内容（UTF-8编码）
                codeContent.append(fileContent).append("\n\n");
            }
        });
        return codeContent.toString();
    }

    /**
     * 过滤掉不需要检查的文件（隐藏文件、node_modules、dist、target、.git）
     */
    private static boolean shouldSkipFile(File file, File rootDir) {
        // 从根目录路径中截取出文件相对于根目录的相对路径。
        String relativePath = FileUtil.subPath(rootDir.getAbsolutePath(), file.getAbsolutePath());
        // 文件名以 . 开头的则跳过 （隐藏文件,例如 .gitignore）
        if (file.getName().startsWith(".")) {
            return true;
        }
        // 如果路径包含 node_modules、dist、target、.git 任意一个（依赖包、构建产物、git文件），则返回true代表跳过
        return relativePath.contains("node_modules" + File.separator) ||
                relativePath.contains("dist" + File.separator) ||
                relativePath.contains("target" + File.separator) ||
                relativePath.contains(".git" + File.separator);
    }

    /**
     * 判断是不是代码文件（只检查 .html/.css/.js/.vue/.ts 等）
     */
    private static boolean isCodeFile(File file) {
        String fileName = file.getName().toLowerCase();
        // 只要扩展名列表中有任意一个扩展名和文件名结尾相同，则认为是需要检查的代码文件
        return CODE_EXTENSIONS.stream().anyMatch(fileName::endsWith);
    }
}
