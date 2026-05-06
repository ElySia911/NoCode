package com.oy.oyaicodemother.core.builder;


import cn.hutool.core.util.RuntimeUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.File;
import java.util.concurrent.TimeUnit;

/**
 * 构建Vue项目
 */
@Slf4j
@Component
public class VueProjectBuilder {

    /**
     * 使用虚拟线程异步构建VUE项目
     *
     * @param projectPath
     */
    public void buildProjectAsync(String projectPath) {
        //虚拟线程是21的新特性，非常轻量
        Thread.ofVirtual().name("vue-builder-" + System.currentTimeMillis())
                // 启动线程
                .start(() -> {
                    try {
                        buildProject(projectPath);
                    } catch (Exception e) {
                        log.error("异步构建 Vue 项目时发送异常：{}", e.getMessage(), e);
                    }
                });
    }

    /**
     * 构建VUE项目
     *
     * @param projectPath 项目根目录路径
     * @return
     */
    public boolean buildProject(String projectPath) {
        File projectDir = new File(projectPath);//将字符串的路径转换为File对象
        //根路径不存在或不是文件夹，就返回false
        if (!projectDir.exists() || !projectDir.isDirectory()) {
            log.error("项目目录不存在：{}", projectPath);
            return false;
        }
        // 检查根目录下是否有package.json文件
        File packageJsonFile = new File(projectDir, "package.json");
        if (!packageJsonFile.exists()) {
            log.error("项目目录中没有 package.json 文件：{}", projectPath);
            return false;
        }

        log.info("开始构建 Vue 项目：{}", projectPath);

        // 执行 npm install
        if (!executeNpmInstall(projectDir)) {
            log.error("npm install 执行失败：{}", projectPath);
            return false;
        }

        // 执行 npm run build
        if (!executeNpmBuild(projectDir)) {
            log.error("npm run build 执行失败：{}", projectPath);
            return false;
        }
        //验证 dist 目录是否生成
        File distDir = new File(projectDir, "dist");
        //如果distDir不存在或不是文件夹，就返回false
        if (!distDir.exists() || !distDir.isDirectory()) {
            log.error("构建完成但 dist 目录未生成：{}", projectPath);
            return false;
        }
        log.info("Vue 项目构建成功，dist目录：{}", projectPath);
        return true;
    }

    /**
     * 执行 npm install 安装依赖
     */
    private boolean executeNpmInstall(File projectDir) {
        log.info("执行 npm install...");
        String command = String.format("%s install", buildCommand("npm")); // npm.cmd install
        return executeCommand(projectDir, command, 300); // 5分钟超时
    }

    /**
     * 执行 npm run build 打包构建
     */
    private boolean executeNpmBuild(File projectDir) {
        log.info("执行 npm run build...");
        String command = String.format("%s run build", buildCommand("npm")); // npm.cmd run build
        return executeCommand(projectDir, command, 180); // 3分钟超时
    }

    /**
     * 根据操作系统构造命令
     *
     * @param baseCommand
     * @return
     */
    private String buildCommand(String baseCommand) {
        if (isWindows()) {
            return baseCommand + ".cmd";
        }
        return baseCommand;
    }

    /**
     * 操作系统检测
     */
    private boolean isWindows() {
        return System.getProperty("os.name").toLowerCase().contains("windows");
    }


    /**
     * 执行任意命令的通用方法
     *
     * @param workingDir     命令执行的工作目录
     * @param command        要执行的命令字符串
     * @param timeoutSeconds 超时时间（秒）
     * @return 是否执行成功
     */
    private boolean executeCommand(File workingDir, String command, int timeoutSeconds) {
        try {
            log.info("在目录 {} 中执行命令: {}", workingDir.getAbsolutePath(), command);
            //Hutool封装的启动进程的方法，第一个null不设置额外环境变量，第二个参数指定命令在哪个目录下运行，第三个参数把命令字符串按空格拆分为数组，比如"npm run dev"拆分为["npm", "run", "dev"]
            Process process = RuntimeUtil.exec(
                    null,
                    workingDir,
                    command.split("\\s+") // 命令分割为数组
            );
            // 等待进程完成，设置超时,如果进程在规定时间内结束，返回true，否则false
            boolean finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS);
            if (!finished) {
                log.error("命令执行超时（{}秒），强制终止进程", timeoutSeconds);
                process.destroyForcibly();//超时则强制终止
                return false;
            }
            int exitCode = process.exitValue();//获取进程退出码，0表示成功，非0表示失败
            if (exitCode == 0) {
                log.info("命令执行成功: {}", command);
                return true;
            } else {
                log.error("命令执行失败，退出码: {}", exitCode);
                return false;
            }
        } catch (Exception e) {
            log.error("执行命令失败: {}, 错误信息: {}", command, e.getMessage());
            return false;
        }
    }


}
