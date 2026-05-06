package com.oy.oyaicodemother.ai.tools;

import cn.hutool.core.io.FileUtil;
import cn.hutool.json.JSONObject;
import com.oy.oyaicodemother.constant.AppConstant;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import dev.langchain4j.agent.tool.ToolMemoryId;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;

/**
 * 文件写入工具
 * 支持 AI 通过工具调用的方式写入文件
 */
@Slf4j
@Component
public class FileWriteTool extends BaseTool {
    @Tool("写入文件到指定路径") //@Tool注解标记的方法会注册成一个工具，模型根据注解内的说明决定何时调用、传什么参数。
    public String writeFile(@P("文件的相对路径") String relativeFilePath,
                            @P("要写入文件的内容") String content,  //@P注解是告诉模型这个参数的用途和类型。
                            @ToolMemoryId Long appId) {         //@ToolMemoryId注解标记的参数会交给框架管理，当模型调用这个工具的时候，这个参数会由框架来注入值，不会交给模型去填

        try {
            Path path = Paths.get(relativeFilePath);//字符串转Path对象
            if (!path.isAbsolute()) {//isAbsolute判断是否绝对路径，不是绝对路径则创建基于 appId 的项目目录
                // 相对路径处理，创建基于 appId 的项目目录
                String projectDirName = "vue_project_" + appId;
                Path projectRoot = Paths.get(AppConstant.CODE_OUTPUT_ROOT_DIR, projectDirName);
                path = projectRoot.resolve(relativeFilePath);//根路径与相对路径拼接得到绝对路径
            }

            //获取父路径，若父路径不为空，则创建父路径的文件夹，否则忽略
            Path parentDir = path.getParent();
            if (parentDir != null) {
                Files.createDirectories(parentDir);
            }
            // 写入文件内容，CREATE为文件不存在则创建，TRUNCATE_EXISTING为文件存在则清空重写
            Files.write(path, content.getBytes(),
                    StandardOpenOption.CREATE,
                    StandardOpenOption.TRUNCATE_EXISTING);
            log.info("成功写入文件: {}", path.toAbsolutePath());
            // 返回相对路径，不能让 AI 把文件绝对路径返回给用户
            return "文件写入成功: " + relativeFilePath;
        } catch (IOException e) {
            String errorMessage = "文件写入失败: " + relativeFilePath + ", 错误: " + e.getMessage();
            log.error(errorMessage, e);
            return errorMessage;
        }

    }

    // 英文名称
    @Override
    public String getToolName() {
        return "writeFile";
    }

    //中文名称
    @Override
    public String getDisplayName() {
        return "写入文件";
    }

    //工具执行结果
    @Override
    public String generateToolExecutedResult(JSONObject arguments) {
        String relativeFilePath = arguments.getStr("relativeFilePath");
        String suffix = FileUtil.getSuffix(relativeFilePath);
        String content = arguments.getStr("content");
        return String.format("""
                [工具调用] %s %s
                ```%s
                %s
                ```
                """, getDisplayName(), relativeFilePath, suffix, content);
    }
}
