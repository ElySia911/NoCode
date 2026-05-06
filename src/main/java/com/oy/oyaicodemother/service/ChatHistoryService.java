package com.oy.oyaicodemother.service;

import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.service.IService;
import com.oy.oyaicodemother.model.dto.chathistory.ChatHistoryQueryRequest;
import com.oy.oyaicodemother.model.entity.ChatHistory;
import com.oy.oyaicodemother.model.entity.User;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;

import java.time.LocalDateTime;

/**
 * 对话历史 服务层。
 *
 * @author Author:OuZiYang
 */
public interface ChatHistoryService extends IService<ChatHistory> {
    /**
     * 添加聊天记录
     *
     * @param appId       应用ID
     * @param message     消息
     * @param messageType 消息类型
     * @param userID      用户id
     * @return 是否超过
     */
    boolean addChatMessage(Long appId, String message, String messageType, Long userID);

    /**
     * 根据应用id删除对话历史
     *
     * @param appId
     * @return
     */
    boolean deleteByAppId(Long appId);


    /**
     * 分页查询APP的对话记录
     *
     * @param appId
     * @param pageSize
     * @param lastCreateTime
     * @param loginUser
     * @return
     */
    Page<ChatHistory> listAppChatHistoryByPage(Long appId, int pageSize, LocalDateTime lastCreateTime, User loginUser);

    /**
     * 加载聊天记录到对话记忆中
     *
     * @param appId      appId
     * @param chatMemory 对话记忆
     * @param maxCount   最多加载多少条
     * @return 加载成功的条数
     */
    int loadChatHistoryToMemory(Long appId, MessageWindowChatMemory chatMemory, int maxCount);

    /**
     * 构造查询条件
     *
     * @param chatHistoryQueryRequest
     * @return
     */
    QueryWrapper getQueryWrapper(ChatHistoryQueryRequest chatHistoryQueryRequest);

}
