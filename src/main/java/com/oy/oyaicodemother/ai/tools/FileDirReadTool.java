package com.oy.oyaicodemother.ai.tools;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import com.oy.oyaicodemother.constant.AppConstant;
import com.oy.oyaicodemother.util.DirectoryTreePrinterUtils;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import dev.langchain4j.agent.tool.ToolMemoryId;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.File;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Set;

/**
 * 文件目录读取工具
 * 使用 Hutool 简化文件操作
 */
@Slf4j
@Component
public class FileDirReadTool extends BaseTool {

    /**
     * 需要忽略的文件和目录
     */
    private static final Set<String> IGNORED_NAMES = Set.of(
            "node_modules", ".git", "dist", "build", ".DS_Store",
            ".env", "target", ".mvn", ".idea", ".vscode", "coverage"
    );

    /**
     * 需要忽略的文件扩展名
     */
    private static final Set<String> IGNORED_EXTENSIONS = Set.of(
            ".log", ".tmp", ".cache", ".lock"
    );

    @Tool("读取目录结构，获取指定目录下的所有文件和子目录信息")
    public String readDir(
            @P("目录的相对路径，为空则读取整个项目结构")
            String relativeDirPath,
            @ToolMemoryId Long appId
    ) {
        try {
            Path path = Paths.get(relativeDirPath == null ? "" : relativeDirPath);//转Path对象
            if (!path.isAbsolute()) {//判断是否绝对路径后取反
                String projectDirName = "vue_project_" + appId;
                Path projectRoot = Paths.get(AppConstant.CODE_OUTPUT_ROOT_DIR, projectDirName);
                path = projectRoot.resolve(relativeDirPath == null ? "" : relativeDirPath);//拼接目录的绝对路径
            }
            File targetDir = path.toFile();//转File对象
            if (!targetDir.exists() || !targetDir.isDirectory()) {//判断targetDir指向的是否存在且是否为目录
                return "错误：目录不存在或不是目录 - " + relativeDirPath;
            }
            StringBuilder structure = new StringBuilder();
            structure.append("项目目录结构:\n");

            //List<File> allFiles = FileUtil.loopFiles(targetDir, file -> !shouldIgnore(file.getName()));

//            allFiles.stream()
//                    .sorted((f1, f2) -> {
//                        int depth1 = getRelativeDepth(targetDir, f1);// 获取文件在目录中的深度
//                        int depth2 = getRelativeDepth(targetDir, f2);
//                        if (depth1 != depth2) {
//                            return Integer.compare(depth1, depth2);//小的在前，浅层文件在前，深在后
//                        }
//                        // 若深度相同，按路径排序
//                        return f1.getPath().compareTo(f2.getPath());
//                    })
//                    // 对每个排好序的file再算一次depth，这里的depth是代表缩进几个"  "的意思，最后拼接到拼接器中
//                    .forEach(file -> {
//                        int depth = getRelativeDepth(targetDir, file);
//                        String indent = "  ".repeat(depth);
//                        structure.append(indent).append(file.getName());
//                    });

            // 调用工具构造目录树并拼接起来
            String directoryTree = DirectoryTreePrinterUtils.directoryTree(targetDir.getPath(), file -> !shouldIgnore(file.getName()));
            structure.append(directoryTree);
            return structure.toString();

        } catch (Exception e) {
            String errorMessage = "读取目录结构失败: " + relativeDirPath + ", 错误: " + e.getMessage();
            log.error(errorMessage, e);
            return errorMessage;
        }
    }

    /**
     * 计算文件相对于根目录的深度
     */
    private int getRelativeDepth(File root, File file) {
        Path rootPath = root.toPath();
        Path filePath = file.toPath();
        // relativize得到相对路径，getNameCount得到相对路径里路径段的个数，减1就是去掉最后文件名那一段就得到深度是多少
        return rootPath.relativize(filePath).getNameCount() - 1;
    }

    /**
     * 判断是否应该忽略该文件或目录
     */
    private boolean shouldIgnore(String fileName) {
        // 检查文件名在 IGNORED_NAMES 里
        if (IGNORED_NAMES.contains(fileName)) {
            return true;
        }

        // 文件名以 IGNORED_EXTENSIONS 结尾
        return IGNORED_EXTENSIONS.stream().anyMatch(fileName::endsWith);
    }

    // 获取工具英文名称
    @Override
    public String getToolName() {
        return "readDir";
    }

    // 获取工具中文名称
    @Override
    public String getDisplayName() {
        return "读取目录";
    }


    // 工具执行结果
    @Override
    public String generateToolExecutedResult(JSONObject arguments) {
        String relativeDirPath = arguments.getStr("relativeDirPath");
        if (StrUtil.isEmpty(relativeDirPath)) {
            relativeDirPath = "根目录";
        }
        return String.format("[工具调用] %s %s", getDisplayName(), relativeDirPath);
    }
}














