package com.oy.oyaicodemother.core.parser;

/**
 * 代码解析器策略接口
 *
 * @param <T>
 */
public interface CodeParser<T> {
    /**
     * 解析代码内容（即将流的内容解析成Java对象）
     *
     * @param codeContent 代码内容
     * @return 解析后的代码对象，HtmlCodeResult或MultiFileCodeResult
     */
    T parseCode(String codeContent);
}
