package com.oy.oyaicodemother.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.core.util.ZipUtil;
import com.oy.oyaicodemother.exception.BusinessException;
import com.oy.oyaicodemother.exception.ErrorCode;
import com.oy.oyaicodemother.exception.ThrowUtils;
import com.oy.oyaicodemother.service.ProjectDownloadService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.FileFilter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Set;

@Service
@Slf4j
public class ProjectDownloadServiceImpl implements ProjectDownloadService {

    //需要过滤的文件和目录名称
    private static final Set<String> IGNORED_NAMES = Set.of(
            ".git",
            "node_modules",
            "dist",
            "build",
            ".DS_Store",
            ".env",
            ".idea",
            ".mvn",
            ".vscode",
            "target"
    );

    //需要过滤的文件扩展名
    private static final Set<String> IGNORED_EXTENSIONS = Set.of(
            ".log",
            ".tmp",
            ".cache"
    );


    /**
     * 下载项目为ZIP
     *
     * @param projectPath      源目录路径
     * @param downloadFileName 下载文件名
     * @param response
     */
    @Override
    public void downloadProjectAsZip(String projectPath, String downloadFileName, HttpServletResponse response) {
        //基础校验
        ThrowUtils.throwIf(StrUtil.isBlank(projectPath), ErrorCode.PARAMS_ERROR, "项目路径不能为空");
        ThrowUtils.throwIf(StrUtil.isBlank(downloadFileName), ErrorCode.PARAMS_ERROR, "下载文件名不能为空");
        File projectDir = new File(projectPath);//将源目录路径转换为File对象
        ThrowUtils.throwIf(!projectDir.exists(), ErrorCode.PARAMS_ERROR, "项目路径不存在");
        ThrowUtils.throwIf(!projectDir.isDirectory(), ErrorCode.PARAMS_ERROR, "项目路径不是一个目录");
        log.info("开始打包下载项目：{} -> {}.zip", projectDir, downloadFileName);
        //设置 HTTP响应头
        response.setStatus(HttpServletResponse.SC_OK);
        response.setContentType("application/zip");
        response.setHeader("Content-Disposition",
                String.format("attachment;filename = \"%s.zip\"", downloadFileName));//告诉浏览器以附件形式下载文件，文件名是downloadFileName.zip
        //定义一个文件过滤器，file为当前遍历的文件
        FileFilter filter = file -> isPathAllowed(projectDir.toPath(), file.toPath());
        //压缩
        try {
            // 输出流：压缩后写入HTTP响应。UTF_8编码。false代表只打包里面的内容，不包含根目录。过滤器。项目根目录。
            ZipUtil.zip(response.getOutputStream(), StandardCharsets.UTF_8, false, filter, projectDir);
            log.info("打包下载项目成功：{} -> {}.zip", projectPath, downloadFileName);
        } catch (Exception e) {
            log.error("打包下载项目失败", e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "打包下载项目失败");
        }
    }


    /**
     * 校验路径是否允许包含在压缩包中，过滤掉不需要压缩的文件/目录
     * 将完整路径拆分为各个段，逐段检查是否命中黑名单（名称黑名单 或 扩展名黑名单），任一段命中则拒绝整条路径。
     *
     * @param projectRoot 项目根目录
     * @param fullPath    完整路径
     * @return 是否允许，为true表示允许包含在压缩包中，为false表示不允许包含在压缩包中
     */
    private boolean isPathAllowed(Path projectRoot, Path fullPath) {
        // 获取相对路径。relativize就是从根目录出发，算出到目标文件的相对路径。例如根目录是/project/myapp，fullPath是/project/myapp/src/main/App.java，则相对路径是src/main/App.java
        Path relativePath = projectRoot.relativize(fullPath);
        // 检查路径中的每一部分，遍历路径的每个路径段（即以 / 分隔的每一部分）。
        for (Path part : relativePath) {
            String partName = part.toString();
            // 检查是否在忽略名称列表中
            if (IGNORED_NAMES.contains(partName)) {
                return false;
            }
            // 检查是否在忽略文件扩展名列表中
            if (IGNORED_EXTENSIONS.stream().anyMatch(partName::endsWith)) {
                return false;
            }
        }
        return true;//如果所有路径段都通过了过滤，则返回 true，表示允许包含在压缩包中
    }
}

