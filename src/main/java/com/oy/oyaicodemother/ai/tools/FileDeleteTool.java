package com.oy.oyaicodemother.ai.tools;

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

@Slf4j
@Component
public class FileDeleteTool extends BaseTool {

    /**
     * 文件删除工具，支持AI通过工具调用的方式删除文件
     *
     * @param relativeFilePath
     * @param appId
     * @return
     */
    @Tool("删除指定路径的文件")
    //@Tool注解标记的方法会注册成一个工具，模型根据注解内的说明决定何时调用、传什么参数。@P注解是告诉模型这个参数的用途和类型。@ToolMemoryId注解标记的参数会交给框架管理，当模型调用这个工具的时候，这个参数会由框架来注入值，不会交给模型去填
    public String deleteFile(@P("文件的相对路径") String relativeFilePath, @ToolMemoryId Long appId) {
        try {
            Path path = Paths.get(relativeFilePath);
            if (!path.isAbsolute()) {//判断是否为绝对路径后取反
                String projectDirName = "vue_project_" + appId;
                Path projectDir = Paths.get(AppConstant.CODE_OUTPUT_ROOT_DIR, projectDirName);
                path = projectDir.resolve(relativeFilePath); //拼接成完整的绝对路径
            }
            if (!Files.exists(path)) {//判断这个path指向的是否存在（只能判断是否存在，不能判断是文件还是文件夹）
                return "警告：文件不存在，无需删除 - " + relativeFilePath;
            }
            if (!Files.isRegularFile(path)) {//isRegularFile判断path指向的是否为文件，若是文件夹则不允许删除
                return "错误：指定路径不是文件，无法删除 - " + relativeFilePath;
            }
            // 安全检查，避免删除重要文件
            String fileName = path.getFileName().toString();//文件名
            if (isImportantFile(fileName)) {
                return "错误：不允许删除重要文件 - " + fileName;
            }
            Files.delete(path);//执行删除
            log.info("成功删除文件：{}", path.toAbsolutePath());
            return "文件删除成功：" + relativeFilePath;
        } catch (IOException e) {
            String errorMessage = "删除文件失败：" + relativeFilePath + ",错误：" + e.getMessage();
            log.error(errorMessage, e);
            return errorMessage;
        }
    }


    /**
     * 判断是否是重要文件，不允许删除
     *
     * @param fileName
     * @return
     */
    private boolean isImportantFile(String fileName) {
        String[] importantFiles = {
                "package.json", "package-lock.json", "yarn.lock", "pnpm-lock.yaml",
                "vite.config.js", "vite.config.ts", "vue.config.js",
                "tsconfig.json", "tsconfig.app.json", "tsconfig.node.json",
                "index.html", "main.js", "main.ts", "App.vue", ".gitignore", "README.md"
        };
        for (String important : importantFiles) {
            if (important.equalsIgnoreCase(fileName)) {//忽略大小写比较
                return true;
            }
        }
        return false;
    }

    // 获取工具英文名称
    @Override
    public String getToolName() {
        return "deleteFile";
    }

    // 获取工具中文名称
    @Override
    public String getDisplayName() {
        return "删除文件";
    }

    // 生成工具执行结果格式（保存到数据库）
    @Override
    public String generateToolExecutedResult(JSONObject arguments) {
        String relativeFilePath = arguments.getStr("relativeFilePath");
        return String.format("[工具调用] %s %s", getDisplayName(), relativeFilePath);
    }
}
