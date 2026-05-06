package com.oy.oyaicodemother.langgraph4j.node;

import com.oy.oyaicodemother.langgraph4j.ai.ImageCollectionPlanService;
import com.oy.oyaicodemother.langgraph4j.ai.ImageCollectionService;
import com.oy.oyaicodemother.langgraph4j.model.ImageCollectionPlan;
import com.oy.oyaicodemother.langgraph4j.model.ImageResource;
import com.oy.oyaicodemother.langgraph4j.model.enums.ImageCategoryEnum;
import com.oy.oyaicodemother.langgraph4j.state.WorkflowContext;
import com.oy.oyaicodemother.langgraph4j.tools.ImageSearchTool;
import com.oy.oyaicodemother.langgraph4j.tools.LogoGeneratorTool;
import com.oy.oyaicodemother.langgraph4j.tools.MermaidDiagramTool;
import com.oy.oyaicodemother.langgraph4j.tools.UndrawIllustrationTool;
import com.oy.oyaicodemother.util.SpringContextUtil;
import lombok.extern.slf4j.Slf4j;
import org.bsc.langgraph4j.action.AsyncNodeAction;
import org.bsc.langgraph4j.prebuilt.MessagesState;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.bsc.langgraph4j.action.AsyncNodeAction.node_async;

/**
 * 图片收集节点的动作
 */
@Slf4j
public class ImageCollectorNode {
    public static AsyncNodeAction<MessagesState<String>> create() {
        return node_async(state -> {
            WorkflowContext context = WorkflowContext.getContext(state);
            String originalPrompt = context.getOriginalPrompt();
            List<ImageResource> collectedImages = new ArrayList<>();// 收集所有工具执行完后的图片结果


            /*String originalPrompt = context.getOriginalPrompt();
            String imageListStr = "";
            try {
                // 通过Spring上下文工具类获取 AI图片收集服务的Bean
                ImageCollectionService imageCollectionService = SpringContextUtil.getBean(ImageCollectionService.class);
                // 使用 AI 服务进行智能图片收集
                imageListStr = imageCollectionService.collectImages(originalPrompt);
            } catch (Exception e) {
                log.error("图片收集失败：{}", e.getMessage(), e);
            }

            // 更新状态
            context.setCurrentStep("图片收集");
            context.setImageListStr(imageListStr);
            return WorkflowContext.saveContext(context);*/


            try {
                // 第一步：获取图片收集计划
                ImageCollectionPlanService planService = SpringContextUtil.getBean(ImageCollectionPlanService.class); // 从Spring上下文工具类获取图片收集计划服务的Bean
                ImageCollectionPlan plan = planService.planImageCollection(originalPrompt); // 用户 prompt 传进去，AI 分析后返回一个 ImageCollectionPlan 对象（就是收集计划）
                log.info("获取到图片收集计划，开始并发执行");

                // 第二步：并发执行各种图片收集任务
                List<CompletableFuture<List<ImageResource>>> futures = new ArrayList<>(); // 用来收集所有并发任务，<List<ImageResource>> 是这个任务完成后的返回值类型

                // ...判断 AI 规划的内容图片任务列表是否为空
                if (plan.getContentImageTasks() != null) {
                    // 获取内容图片搜索工具的Bean
                    ImageSearchTool imageSearchTool = SpringContextUtil.getBean(ImageSearchTool.class);
                    // 遍历内容图片任务列表，每次循环取出一个 ImageSearchTask任务，赋值给 task。有几个任务就循环几次
                    for (ImageCollectionPlan.ImageSearchTask task : plan.getContentImageTasks()) {
                        // task.query()取出这个任务的搜索关键词，调用工具执行搜图任务。supplyAsync(...)把这个Lambda表达式提交给线程池异步执行，立刻然后返回一个 CompletableFuture 对象（不等搜图完成）,把这个对象放进futures列表里
                        futures.add(CompletableFuture.supplyAsync(() ->
                                imageSearchTool.searchContentImages(task.query())));
                    }
                }

                // ...判断 AI 规划的插画图片任务列表是否为空
                if (plan.getIllustrationTasks() != null) {
                    // 获取插画图片搜索工具的Bean
                    UndrawIllustrationTool illustrationTool = SpringContextUtil.getBean(UndrawIllustrationTool.class);
                    // 遍历插画图片任务列表，每次循环取出一个 IllustrationTasks任务，赋值给task
                    for (ImageCollectionPlan.IllustrationTask task : plan.getIllustrationTasks()) {
                        // 取出这个任务的搜索关键词，调用工具执行搜图任务。supplyAsync(...)把这个Lambda表达式提交给线程池异步执行，立刻然后返回一个 CompletableFuture 对象（不等搜图完成）,把这个对象放进futures列表里
                        futures.add(CompletableFuture.supplyAsync(() ->
                                illustrationTool.searchIllustrations(task.query())));
                    }
                }

                // ...判断 AI 规划的架构图任务列表是否为空
                if (plan.getDiagramTasks() != null) {
                    // 获取架构图生成工具的Bean
                    MermaidDiagramTool diagramTool = SpringContextUtil.getBean(MermaidDiagramTool.class);
                    // 遍历架构图任务列表，每次取出一个任务，赋值给task
                    for (ImageCollectionPlan.DiagramTask task : plan.getDiagramTasks()) {
                        // 取出这个任务的mermaidCode代码和描述，调用工具执行架构图的构造。同样supplyAsync(...)把Lambda交给线程池异步执行，立刻返回一个 CompletableFuture 对象（不等架构图生成完成）,把这个对象放进futures列表里
                        futures.add(CompletableFuture.supplyAsync(() ->
                                diagramTool.generateMermaidDiagram(task.mermaidCode(), task.description())));
                    }
                }

                // ...判断 AI 规划的Logo任务列表是否为空
                if (plan.getLogoTasks() != null) {
                    // 获取Logo生成工具的Bean
                    LogoGeneratorTool logoTool = SpringContextUtil.getBean(LogoGeneratorTool.class);
                    for (ImageCollectionPlan.LogoTask task : plan.getLogoTasks()) {
                        futures.add(CompletableFuture.supplyAsync(() ->
                                logoTool.generateLogos(task.description())));
                    }
                }


                // 之所以合并成一个任务，是因为futures列表里的任务数量是由AI决定的，用户输入的prompt不同，AI规划的任务数量就不同，所以无法预知有多少个任务，所以用allOf将多个任务合并成一个大的任务
                CompletableFuture<Void> allTasks = CompletableFuture.allOf(
                    // allOf方法接收一个数组，将futures列表转换成新的数组，数组类型是CompletableFuture类型，这个方法作用是：把futures列表里多个任务合并成一个新任务allTasks，返回一个CompletableFuture<Void>类型，Void表示不关心返回值，只关心任务全部完成没有，不关心每个任务的返回值
                        futures.toArray(new CompletableFuture[0]));
                allTasks.join();// 堵塞主线程，直到allTasks完成（多个并发任务都执行完了）

                // 收集所有结果，此时futures列表的任务都已经完成
                for (CompletableFuture<List<ImageResource>> future : futures) {
                    // get方法取出这个任务的返回值，即这个工具调用返回的图片列表，赋值给images
                    List<ImageResource> images = future.get();
                    // 如果images不为空，把里面的图片追加到collectedImages里面，addAll方法是把一个列表的所有元素加入到另一个列表
                    if (images != null) {
                        collectedImages.addAll(images);
                    }
                }
                log.info("并发图片收集完成，共收集到 {} 张图片", collectedImages.size());


            } catch (Exception e) {
                log.error("图片收集失败：{}", e.getMessage(), e);
            }
            // 更新WorkflowContext
            context.setCurrentStep("图片收集");
            context.setImageList(collectedImages);
            return WorkflowContext.saveContext(context);
        });
    }
}
