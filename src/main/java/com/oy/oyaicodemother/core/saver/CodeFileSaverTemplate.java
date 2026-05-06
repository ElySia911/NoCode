package com.oy.oyaicodemother.core.saver;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.oy.oyaicodemother.constant.AppConstant;
import com.oy.oyaicodemother.exception.BusinessException;
import com.oy.oyaicodemother.exception.ErrorCode;
import com.oy.oyaicodemother.model.enums.CodeGenTypeEnum;

import java.io.File;
import java.nio.charset.StandardCharsets;

/**
 * 代码文件保存器模板
 * 定义统一的保存流程，差异化交给子类实现
 *
 * @param <T>
 */
public abstract class CodeFileSaverTemplate<T> {
    private static final String FILE_SAVE_ROOT_DIR = AppConstant.CODE_OUTPUT_ROOT_DIR;

    /**
     * 模板方法，保存代码文件的标准流程
     *
     * @param result 代码结果对象
     * @param appId  应用ID
     * @return 保存的目录
     */
    public final File saveCode(T result, Long appId) {
        //验证输入
        validateInput(result);
        //构造唯一目录
        String baseDirPath = buildUniqueDir(appId);
        //保存文件（具体实现交给子类）
        saveFiles(result, baseDirPath);
        //返回文件目录对象
        return new File(baseDirPath);
    }


    /**
     * 验证输入参数（可由子类覆盖）
     *
     * @param result 代码结果对象（HtmlCodeResult 或 MultiFileCodeResult）
     */
    protected void validateInput(T result) {
        if (result == null) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "代码结果对象不能为空");
        }
    }

    /**
     * 构建文件的唯一路径
     *
     * @param appId 应用id
     * @return 目录路径
     */
    protected final String buildUniqueDir(Long appId) {
        if (appId == null) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "应用 ID 不能为空");
        }
        String codeType = getCodeType().getValue();
        //构建唯一目录名：{bizType}_{唯一ID}
        String uniqueDirName = StrUtil.format("{}_{}", codeType, appId);
        String dirPath = FILE_SAVE_ROOT_DIR + File.separator + uniqueDirName;
        FileUtil.mkdir(dirPath);
        return dirPath;
    }


    /**
     * 写入单个文件的工具方法
     *
     * @param dirPath  目录路径
     * @param filename 文件名
     * @param content  文件内容
     */
    protected final void writeToFile(String dirPath, String filename, String content) {
        if (StrUtil.isNotBlank(content)) {
            String filePath = dirPath + File.separator + filename;
            FileUtil.writeString(content, filePath, StandardCharsets.UTF_8);
        }
    }


    /**
     * 获取代码类型（由子类实现）
     *
     * @return 代码生成类型枚举
     */
    protected abstract CodeGenTypeEnum getCodeType();

    /**
     * 保存文件（由子类实现）
     *
     * @param result      代码结果对象（HtmlCodeResult 或 MultiFileCodeResult）
     * @param baseDirPath 基础目录路径
     */
    protected abstract void saveFiles(T result, String baseDirPath);
}
