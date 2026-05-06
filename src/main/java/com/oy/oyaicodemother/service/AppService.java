package com.oy.oyaicodemother.service;

import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.service.IService;
import com.oy.oyaicodemother.model.dto.app.AppAddRequest;
import com.oy.oyaicodemother.model.dto.app.AppQueryRequest;
import com.oy.oyaicodemother.model.entity.App;
import com.oy.oyaicodemother.model.entity.User;
import com.oy.oyaicodemother.model.vo.AppVO;
import reactor.core.publisher.Flux;

import java.util.List;

/**
 * 应用 服务层。
 *
 * @author Author:OuZiYang
 */
public interface AppService extends IService<App> {

    //--------------------------集成AI代码生成和管理系统---------------------------

    /**
     * 创建应用
     * @param appAddRequest
     * @param loginUser
     * @return
     */
    Long addApp(AppAddRequest appAddRequest, User loginUser);

    /**
     * 对话生成应用代码
     *
     * @param appId     应用ID
     * @param message   提示词
     * @param loginUser 登录用户
     * @return
     */
    Flux<String> chatToGenCode(Long appId, String message, User loginUser);

    /**
     * 部署
     *
     * @param appId     应用ID
     * @param loginUser 登录用户
     * @return 可访问的部署地址
     */
    String deployApp(Long appId, User loginUser);


    /**
     * 异步生成应用截图并更新封面
     *
     * @param appId 应用ID
     * @param appUrl 应用访问URL
     */
    void generateAppScreenshotAsync(Long appId, String appUrl);


    //--------------------------以下为CRUD---------------------------


    /**
     * 获取应用视图对象（脱敏，关联用户脱敏信息）
     *
     * @param app 应用实体
     * @return 应用视图
     */
    AppVO getAppVO(App app);


    /**
     * 批量获取应用视图对象列表（脱敏，关联用户脱敏信息）
     *
     * @param appList 应用实体列表
     * @return 应用视图列表
     */
    List<AppVO> getAppVOList(List<App> appList);

    /**
     * 构造应用查询条件
     *
     * @param appQueryRequest
     * @return
     */
    QueryWrapper getQueryWrapper(AppQueryRequest appQueryRequest);


}
