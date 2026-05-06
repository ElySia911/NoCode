package com.oy.oyaicodemother.controller;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.oy.oyaicodemother.ai.AiCodeGenTypeRoutingService;
import com.oy.oyaicodemother.annotation.AuthCheck;
import com.oy.oyaicodemother.common.BaseResponse;
import com.oy.oyaicodemother.common.DeleteRequest;
import com.oy.oyaicodemother.common.ResultUtils;
import com.oy.oyaicodemother.constant.AppConstant;
import com.oy.oyaicodemother.constant.UserConstant;
import com.oy.oyaicodemother.exception.BusinessException;
import com.oy.oyaicodemother.exception.ErrorCode;
import com.oy.oyaicodemother.exception.ThrowUtils;
import com.oy.oyaicodemother.model.dto.app.*;
import com.oy.oyaicodemother.model.entity.App;
import com.oy.oyaicodemother.model.entity.User;
import com.oy.oyaicodemother.model.enums.CodeGenTypeEnum;
import com.oy.oyaicodemother.model.vo.AppVO;
import com.oy.oyaicodemother.ratelimter.annotation.RateLimit;
import com.oy.oyaicodemother.ratelimter.enums.RateLimitType;
import com.oy.oyaicodemother.service.AppService;
import com.oy.oyaicodemother.service.ProjectDownloadService;
import com.oy.oyaicodemother.service.UserService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.io.File;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;


@RestController
@RequestMapping("/app")
public class AppController {

    @Resource
    private AppService appService;

    @Resource
    private UserService userService;

    @Resource
    private ProjectDownloadService projectDownloadService;


    /**
     * 流式返回数据，这个接口不是一次性返回全部数据，而是一个持续的数据流
     * MediaType.TEXT_EVENT_STREAM_VALUE 的实际值是字符串 "text/event-stream"，这是 SSE服务器推送事件的标准MIME类型。
     *
     * @param appId   应用 ID
     * @param message 消息
     * @param request
     * @return Flux<ServerSentEvent < String>> 流式返回SSE对象
     */
    @GetMapping(value = "chat/gen/code", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @RateLimit(limitType = RateLimitType.USER, rate = 5, rateInterval = 60, message = "AI 对话请求过于频繁，请稍后再试")
    public Flux<ServerSentEvent<String>> chatToGenCode(@RequestParam Long appId, @RequestParam String message, HttpServletRequest request) {
        //参数校验
        ThrowUtils.throwIf(appId == null || appId < 0, ErrorCode.PARAMS_ERROR, "应用 ID 错误");
        ThrowUtils.throwIf(StrUtil.isBlank(message), ErrorCode.PARAMS_ERROR, "提示词不能为空");
        //获取当前登录用户
        User loginUser = userService.getLoginUser(request);
        //调用服务层生成代码（流式）
        Flux<String> contentFlux = appService.chatToGenCode(appId, message, loginUser);
        //对流中产生的每一块数据chunk都调用map方法
        return contentFlux.map(chunk -> {
                    Map<String, String> wrapper = Map.of("d", chunk);   //1.把chunk字符串包装成Map，key为d，value为chunk
                    String jsonStr = JSONUtil.toJsonStr(wrapper);   //2.把Map转换成JSON字符串，避免了数据推送给前端时候，破坏SSE协议格式
                    return ServerSentEvent.<String>builder()    //3.建筑者模式：把JSON字符串包装成ServerSentEvent对象
                            .data(jsonStr)  //.data()设置数据内容，JSON字符串作为SSE的data
                            .build();   // 构建出 ServerSentEvent 对象
                })
                //concatWith目的是等流中的数据推送完后，额外追加一条推送完毕的消息，因为SSE是持久连接，AI推送完，不会自动断开，前端无法判断"是 AI 在思考，还是真的结束了"
                .concatWith(Mono.just(
                        //发送结束事件，前端监听到 event === "done" 时，就知道代码已经全部生成完毕
                        ServerSentEvent.<String>builder()
                                .event("done")//.event()设置事件名
                                .data("")
                                .build()
                ));
    }

    /**
     * 应用部署
     *
     * @param appDeployRequest 部署请求
     * @param request          请求
     * @return 部署 URL
     */
    @PostMapping("/deploy")
    public BaseResponse<String> deployApp(@RequestBody AppDeployRequest appDeployRequest, HttpServletRequest request) {
        ThrowUtils.throwIf(appDeployRequest == null, ErrorCode.PARAMS_ERROR);
        Long appId = appDeployRequest.getAppId();
        ThrowUtils.throwIf(appId == null || appId <= 0, ErrorCode.PARAMS_ERROR, "应用 ID 不能为空");
        // 获取当前登录用户
        User loginUser = userService.getLoginUser(request);
        // 调用服务部署应用
        String deployUrl = appService.deployApp(appId, loginUser);
        return ResultUtils.success(deployUrl);
    }


    /**
     * 下载应用代码
     *
     * @param appId    应用ID
     * @param request  请求
     * @param response 响应
     */
    @GetMapping("/download/{appId}")
    public void downloadAppCode(@PathVariable Long appId,
                                HttpServletRequest request,
                                HttpServletResponse response) {
        // 1. 基础校验
        ThrowUtils.throwIf(appId == null || appId <= 0, ErrorCode.PARAMS_ERROR, "应用ID无效");
        // 2. 查询应用信息
        App app = appService.getById(appId);
        ThrowUtils.throwIf(app == null, ErrorCode.NOT_FOUND_ERROR, "应用不存在");
        // 3. 权限校验：只有应用创建者可以下载代码
        User loginUser = userService.getLoginUser(request);
        if (!app.getUserId().equals(loginUser.getId())) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权限下载该应用代码");
        }
        // 4. 构建应用代码目录路径（生成目录，非部署目录）
        String codeGenType = app.getCodeGenType();
        String sourceDirName = codeGenType + "_" + appId;
        String sourceDirPath = AppConstant.CODE_OUTPUT_ROOT_DIR + File.separator + sourceDirName;//源目录路径
        // 5. 检查代码目录是否存在
        File sourceDir = new File(sourceDirPath);
        ThrowUtils.throwIf(!sourceDir.exists() || !sourceDir.isDirectory(),
                ErrorCode.NOT_FOUND_ERROR, "应用代码不存在，请先生成代码");
        // 6. 生成下载文件名（不建议添加中文内容）
        String downloadFileName = String.valueOf(appId);
        // 7. 调用通用下载服务
        projectDownloadService.downloadProjectAsZip(sourceDirPath, downloadFileName, response);
    }


    // ==================== 用户使用的接口 ====================

    /**
     * 创建应用
     */
    @PostMapping("/add")
    public BaseResponse<Long> addApp(@RequestBody AppAddRequest appAddRequest, HttpServletRequest request) {
        ThrowUtils.throwIf(appAddRequest == null, ErrorCode.PARAMS_ERROR);
        User loginUser = userService.getLoginUser(request);
        Long appId = appService.addApp(appAddRequest, loginUser);
        return ResultUtils.success(appId);
    }

    /**
     * 更新自己的应用（仅支持修改应用名称）
     */
    @PostMapping("/update")
    public BaseResponse<Boolean> updateApp(@RequestBody AppUpdateRequest appUpdateRequest, HttpServletRequest
            request) {
        if (appUpdateRequest == null || appUpdateRequest.getId() == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        User loginUser = userService.getLoginUser(request);
        long id = appUpdateRequest.getId();
        //判断旧的应用是否存在，因为只有存在才能更新
        App oldApp = appService.getById(id);
        ThrowUtils.throwIf(oldApp == null, ErrorCode.NOT_FOUND_ERROR);
        //仅本人可以更新
        if (!oldApp.getUserId().equals(loginUser.getId())) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR);
        }
        App app = new App();
        app.setId(id);
        app.setAppName(appUpdateRequest.getAppName());
        //设置编辑时间
        app.setEditTime(LocalDateTime.now());
        boolean result = appService.updateById(app);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
        return ResultUtils.success(true);
    }

    /**
     * 删除应用（本人和管理员）
     */
    @PostMapping("/delete")
    public BaseResponse<Boolean> deleteApp(@RequestBody DeleteRequest deleteRequest, HttpServletRequest request) {
        if (deleteRequest == null || deleteRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        User loginUser = userService.getLoginUser(request);
        App oldApp = appService.getById(deleteRequest.getId());
        ThrowUtils.throwIf(oldApp == null, ErrorCode.NOT_FOUND_ERROR);
        //仅本人和管理员可删除
        if (!oldApp.getUserId().equals(loginUser.getId()) && !UserConstant.ADMIN_ROLE.equals(loginUser.getUserRole())) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR);
        }
        boolean result = appService.removeById(deleteRequest.getId());
        return ResultUtils.success(result);
    }

    /**
     * 根据 id 查看应用详情（脱敏，关联用户脱敏信息）
     */
    @GetMapping("/get/vo")
    public BaseResponse<AppVO> getAppVOById(long id) {
        ThrowUtils.throwIf(id <= 0, ErrorCode.PARAMS_ERROR);
        App app = appService.getById(id);
        ThrowUtils.throwIf(app == null, ErrorCode.NOT_FOUND_ERROR);
        return ResultUtils.success(appService.getAppVO(app));
    }

    /**
     * 分页查询自己的应用列表（支持按名称查询，每页最多 20 个）
     */
    @PostMapping("/my/list/page/vo")
    public BaseResponse<Page<AppVO>> listMyAppVOByPage(@RequestBody AppQueryRequest
                                                               appQueryRequest, HttpServletRequest request) {
        ThrowUtils.throwIf(appQueryRequest == null, ErrorCode.PARAMS_ERROR);
        User loginUser = userService.getLoginUser(request);
        //限制每一页最多20个
        long pageSize = appQueryRequest.getPageSize();//页面数量大小
        ThrowUtils.throwIf(pageSize > 20, ErrorCode.PARAMS_ERROR, "每页最多查询20个应用");
        long pageNum = appQueryRequest.getPageNum();//页号
        //只查询当前用户的应用
        appQueryRequest.setUserId(loginUser.getId());
        QueryWrapper queryWrapper = appService.getQueryWrapper(appQueryRequest);//构造查询条件器
        Page<App> appPage = appService.page(Page.of(pageNum, pageSize), queryWrapper);//返回原始的App分页列表
        //脱敏封装
        Page<AppVO> appVOPage = new Page<>(pageNum, pageSize, appPage.getTotalRow());//新建一个空的分页对象，只复用分页元信息
        List<AppVO> appVOList = appService.getAppVOList(appPage.getRecords());//获取脱敏的AppVO列表
        appVOPage.setRecords(appVOList);
        return ResultUtils.success(appVOPage);
    }

    /**
     * 分页查询精选应用列表（priority > 0，支持按名称查询，每页最多 20 个）
     */
    @PostMapping("/good/list/page/vo")
    @Cacheable(value = "good_app_page", // 这个方法的缓存数据存到Redis的good_app_page这个缓存空间
            key = "T(com.oy.oyaicodemother.util.CacheKeyUtils).generateKey(#appQueryRequest)",// 指定缓存key的生成方式：把 这个方法的 appQueryRequest 对象传给 CacheKeyUtils.generateKey() 方法，生成一个 MD5 字符串作为 Redis 的 Key
            condition = "#appQueryRequest.pageNum<=10"//指定缓存生效的条件：只有当请求的页面 pageNum<=10时，才缓存
    )
    public BaseResponse<Page<AppVO>> listGoodAppVOByPage(@RequestBody AppQueryRequest appQueryRequest) {
        ThrowUtils.throwIf(appQueryRequest == null, ErrorCode.PARAMS_ERROR);
        //限制每一页最多20个
        long pageSize = appQueryRequest.getPageSize();//页面数量大小
        ThrowUtils.throwIf(pageSize > 20, ErrorCode.PARAMS_ERROR, "每页最多查询20个应用");
        long pageNum = appQueryRequest.getPageNum();//页号
        appQueryRequest.setPriority(AppConstant.GOOD_APP_PRIORITY);//设置查询条件为精选应用
        QueryWrapper queryWrapper = appService.getQueryWrapper(appQueryRequest);//构造查询条件器
        Page<App> appPage = appService.page(Page.of(pageNum, pageSize), queryWrapper);//返回原始精选的App分页列表
        //脱敏封装
        Page<AppVO> appVOPage = new Page<>(pageNum, pageSize, appPage.getTotalRow());//新建一个空的分页对象，只复用分页元信息
        List<AppVO> appVOList = appService.getAppVOList(appPage.getRecords());//获取脱敏的AppVO精选列表
        appVOPage.setRecords(appVOList);
        return ResultUtils.success(appVOPage);
    }

    // ==================== 管理员使用的接口 ====================

    /**
     * 管理员根据 id 删除任意应用
     */
    @PostMapping("/admin/delete")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Boolean> deleteAppByAdmin(@RequestBody DeleteRequest deleteRequest) {
        ThrowUtils.throwIf(deleteRequest == null || deleteRequest.getId() <= 0, ErrorCode.PARAMS_ERROR);
        App oldApp = appService.getById(deleteRequest.getId());
        ThrowUtils.throwIf(oldApp == null, ErrorCode.NOT_FOUND_ERROR);
        boolean result = appService.removeById(deleteRequest.getId());
        return ResultUtils.success(result);
    }

    /**
     * 管理员更新任意应用（支持更新名称、封面、优先级）
     */
    @PostMapping("/admin/update")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Boolean> updateAppByAdmin(@RequestBody AppAdminUpdateRequest appAdminUpdateRequest) {
        ThrowUtils.throwIf(appAdminUpdateRequest == null || appAdminUpdateRequest.getId() == null, ErrorCode.PARAMS_ERROR);
        App oldApp = appService.getById(appAdminUpdateRequest.getId());
        ThrowUtils.throwIf(oldApp == null, ErrorCode.NOT_FOUND_ERROR);
        App app = new App();
        BeanUtil.copyProperties(appAdminUpdateRequest, app);
        app.setEditTime(LocalDateTime.now());
        boolean result = appService.updateById(app);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
        return ResultUtils.success(true);
    }

    /**
     * 管理员分页查询应用列表（支持按除时间外的任意字段查询，不限页大小）
     */
    @PostMapping("/admin/list/page/vo")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Page<AppVO>> listAppVOByPageByAdmin(@RequestBody AppQueryRequest appQueryRequest) {
        ThrowUtils.throwIf(appQueryRequest == null, ErrorCode.PARAMS_ERROR);
        long pageNum = appQueryRequest.getPageNum();
        long pageSize = appQueryRequest.getPageSize();

        QueryWrapper queryWrapper = appService.getQueryWrapper(appQueryRequest);//构造查询条件器
        Page<App> appPage = appService.page(Page.of(pageNum, pageSize), queryWrapper);//返回原始的App分页列表
        Page<AppVO> appVOPage = new Page<>(pageNum, pageSize, appPage.getTotalRow());//新建一个空的分页对象，只复用分页元信息
        List<AppVO> appVOList = appService.getAppVOList(appPage.getRecords());//获取脱敏的AppVO列表
        appVOPage.setRecords(appVOList);
        return ResultUtils.success(appVOPage);
    }

    /**
     * 管理员根据 id 查看应用详情
     */
    @GetMapping("/admin/get/vo")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<AppVO> getAppVOByIdByAdmin(long id) {
        ThrowUtils.throwIf(id <= 0, ErrorCode.PARAMS_ERROR);
        App app = appService.getById(id);
        ThrowUtils.throwIf(app == null, ErrorCode.NOT_FOUND_ERROR);
        return ResultUtils.success(appService.getAppVO(app));
    }

}
