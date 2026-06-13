package com.comm.demo.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.comm.demo.entity.Collection;
import com.comm.demo.entity.CommunityInfo;
import com.comm.demo.entity.Notice;
import com.comm.demo.entity.Post;
import com.comm.demo.entity.ServiceInfo;
import com.comm.demo.mapper.CollectionMapper2;
import com.comm.demo.service.CollectionService;
import com.comm.demo.service.CommunityInfoService;
import com.comm.demo.service.NoticeService;
import com.comm.demo.service.PostService;
import com.comm.demo.service.ServiceInfoService;
import com.comm.demo.service.UserService;
import com.comm.demo.util.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/collection")
public class CollectionController {

    private static final Logger log = LoggerFactory.getLogger(CollectionController.class);

    @Autowired
    private CollectionService collectionService;
    
    @Autowired
    private CollectionMapper2 collectionMapper2;
    
    @Autowired
    private PostService postService;
    
    @Autowired
    private NoticeService noticeService;
    
    @Autowired
    private ServiceInfoService serviceInfoService;
    
    @Autowired
    private UserService userService;
    
    @Autowired
    private CommunityInfoService communityInfoService;

    private boolean isAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities() != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    // 获取用户的收藏列表，支持类型筛选和关键词搜索
    @GetMapping("/list")
    public Result<?> getCollectionList(@RequestParam(defaultValue = "1") Integer pageNum,
                                              @RequestParam(defaultValue = "10") Integer pageSize,
                                              @RequestParam(required = false) Integer type,
                                              @RequestParam(required = false) String keyword) {
        // 从Token中获取当前用户ID
        Long userId = getCurrentUserId();
        if (userId == null) {
            return Result.error("请先登录");
        }
        
        // 使用已实现的方法获取所有收藏，Service层已处理过滤和排序
        List<Collection> collections = collectionService.getCollectionsByUserId(userId, type);
        
        // 如果数据库中没有数据，返回空结果
        if (collections.isEmpty()) {
            Map<String, Object> result = new HashMap<>();
            result.put("records", List.of());
            result.put("total", 0);
            result.put("size", pageSize);
            result.put("current", pageNum);
            result.put("pages", 0);
            
            return Result.success(result);
        }
        
        // 为真实数据添加必要的字段，确保前端能够正确显示
            List<Map<String, Object>> enhancedCollections = new ArrayList<>();
            for (Collection collection : collections) {
                try {
                    Map<String, Object> enhancedData = new HashMap<>();
                    enhancedData.put("id", collection.getId());
                    enhancedData.put("userId", collection.getUserId());
                    enhancedData.put("targetId", collection.getTargetId());
                    enhancedData.put("targetType", collection.getTargetType());
                    enhancedData.put("createTime", collection.getCreateTime());
                    enhancedData.put("collectTime", collection.getCreateTime()); // 前端需要的收藏时间字段
                    
                    // 安全获取 targetType
                    int targetType = collection.getTargetType() != null ? collection.getTargetType() : 0;
                    
                    // 添加类型名称
                    String typeName = "其他";
                    switch (targetType) {
                        case 1:
                            typeName = "帖子";
                            break;
                        case 2:
                            typeName = "通知";
                            break;
                        case 3:
                            typeName = "服务";
                            break;
                        case 4:
                            typeName = "社区活动";
                            break;
                    }
                    enhancedData.put("typeName", typeName);
                    
                    // 添加前端需要的字符串类型type
                    String stringType = "other";
                    switch (targetType) {
                        case 1:
                            stringType = "post";
                            break;
                        case 2:
                            stringType = "notice";
                            break;
                        case 3:
                            stringType = "service";
                            break;
                        case 4:
                            stringType = "community";
                            break;
                    }
                    enhancedData.put("type", stringType);
                    
                    // 根据targetId和targetType查询对应内容的标题和内容
                    String title = "收藏内容" + collection.getTargetId();
                    String description = "这是收藏的内容详情...";
                    
                    try {
                        switch (targetType) {
                            case 1: // 帖子类型
                                Post post = postService.getById(collection.getTargetId());
                                if (post != null) {
                                    title = post.getTitle();
                                    description = post.getContent() != null ? post.getContent() : ""; 
                                    if (description.length() > 100) {
                                        description = description.substring(0, 100) + "...";
                                    }
                                } else {
                                    title = "帖子已删除";
                                    description = "该内容已被删除";
                                }
                                break;
                            case 2: // 通知类型
                                Notice notice = noticeService.getById(collection.getTargetId());
                                if (notice != null && notice.getStatus() == 1) { 
                                    title = "公告：" + notice.getTitle();
                                    description = notice.getContent() != null ? notice.getContent() : "";
                                    if (description.length() > 100) {
                                        description = description.substring(0, 100) + "...";
                                    }
                                } else {
                                    title = "通知已失效";
                                    description = "该通知已被删除或撤回";
                                }
                                break;
                            case 3: // 服务类型
                                ServiceInfo serviceInfo = serviceInfoService.getById(collection.getTargetId());
                                if (serviceInfo != null) {
                                    title = serviceInfo.getName();
                                    description = serviceInfo.getDescription() != null ? serviceInfo.getDescription() : "";
                                    if (description.length() > 100) {
                                        description = description.substring(0, 100) + "...";
                                    }
                                } else {
                                    title = "服务已下架";
                                    description = "该服务信息已不再提供";
                                }
                                break;
                        }
                    } catch (Exception e) {
                        log.error("获取收藏详情失败: targetId={}, targetType={}, error={}", 
                            collection.getTargetId(), targetType, e.getMessage());
                        title = "获取内容失败";
                        description = "无法加载详细内容";
                    }
                    
                    enhancedData.put("title", title);
                    enhancedData.put("description", description);
                    
                    enhancedCollections.add(enhancedData);
                } catch (Exception e) {
                    log.error("处理收藏项失败: id={}, error={}", collection.getId(), e.getMessage());
                    // 继续处理下一个，不中断整个列表加载
                }
            }
        
        // 如果有关键词搜索，过滤标题和描述中包含关键词的数据
        if (keyword != null && !keyword.isEmpty()) {
            List<Map<String, Object>> filteredCollections = new ArrayList<>();
            String lowerKeyword = keyword.toLowerCase();
            for (Map<String, Object> item : enhancedCollections) {
                String title = (String) item.getOrDefault("title", "");
                String description = (String) item.getOrDefault("description", "");
                
                // 检查标题或描述是否包含关键词（不区分大小写）
                if ((title != null && title.toLowerCase().contains(lowerKeyword)) || 
                    (description != null && description.toLowerCase().contains(lowerKeyword))) {
                    filteredCollections.add(item);
                }
            }
            enhancedCollections = filteredCollections;
        }
        
        // 手动分页
        int total = enhancedCollections.size();
        int start = (pageNum - 1) * pageSize;
        int end = Math.min(start + pageSize, total);
        List<Map<String, Object>> pageContent = start < total ? enhancedCollections.subList(start, end) : List.of();
        
        // 构建分页结果
        Map<String, Object> result = new HashMap<>();
        result.put("records", pageContent);
        result.put("total", total);
        result.put("size", pageSize);
        result.put("current", pageNum);
        result.put("pages", (total + pageSize - 1) / pageSize);
        
        return Result.success(result);
    }

    // 检查是否已收藏
    @GetMapping("/is-collected")
    public Result<?> isCollected(@RequestParam Long userId,
                                        @RequestParam Long itemId,
                                        @RequestParam Integer type) {
        Long safeUserId = userId;
        if (!isAdmin()) {
            safeUserId = getCurrentUserId();
        }
        if (safeUserId == null) {
            return Result.unauthorized();
        }
        boolean isCollected = collectionService.isCollected(safeUserId, itemId, type);
        return Result.success(isCollected);
    }
    
    // 检查是否已收藏（兼容前端新API）
    @GetMapping("/check")
    public Result<?> checkCollection(@RequestParam String type, 
                                      @RequestParam Long targetId) {
        // 从Token中获取当前用户ID
        Long userId = getCurrentUserId();
        Map<String, Boolean> resultMap = new HashMap<>();
        
        if (userId == null) {
            // 未登录用户默认未收藏，不返回错误
            resultMap.put("isFavorite", false);
            return Result.success(resultMap);
        }
        
        boolean isFavorite = collectionService.isCollected(userId, targetId, convertTypeToInteger(type));
        // 返回JSON对象而不是字符串
        resultMap.put("isFavorite", isFavorite);
        return Result.success(resultMap);
    }
    
    // 根据类型和目标ID删除收藏
    @DeleteMapping("/remove")
    public Result<?> removeByTypeAndTargetId(@RequestParam String type,
                                             @RequestParam Long targetId) {
        // 从Token中获取当前用户ID
        Long userId = getCurrentUserId();
        if (userId == null) {
            return Result.error("请先登录");
        }
        LambdaQueryWrapper<Collection> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(Collection::getUserId, userId);
        queryWrapper.eq(Collection::getTargetId, targetId);
        queryWrapper.eq(Collection::getTargetType, convertTypeToInteger(type));
        boolean success = collectionService.remove(queryWrapper);
        return success ? Result.success() : Result.error("删除失败");
    }
    
    // 创建收藏
    @PostMapping
    public Result<?> createCollection(@RequestBody Collection collection) {
        // 从Token中获取当前用户ID
        Long userId = getCurrentUserId();
        if (userId == null) {
            return Result.error("请先登录");
        }
        collection.setUserId(userId);
        boolean success = collectionService.save(collection);
        return success ? Result.success() : Result.error("收藏失败");
    }
    
    // 获取收藏详情
    @GetMapping("/{id}")
    public Result<?> getCollectionById(@PathVariable Long id) {
        // 从Token中获取当前用户ID
        Long userId = getCurrentUserId();
        if (userId == null) {
            return Result.error("请先登录");
        }
        
        // 查询收藏信息
        Collection collection = collectionService.getById(id);
        if (collection == null) {
            return Result.notFound();
        }
        
        // 检查是否为当前用户的收藏
        if (!collection.getUserId().equals(userId)) {
            return Result.error("无权查看他人收藏");
        }
        
        // 构建返回结果，与列表接口保持一致的格式
        Map<String, Object> enhancedData = new HashMap<>();
        enhancedData.put("id", collection.getId());
        enhancedData.put("userId", collection.getUserId());
        enhancedData.put("targetId", collection.getTargetId());
        enhancedData.put("targetType", collection.getTargetType());
        enhancedData.put("createTime", collection.getCreateTime());
        enhancedData.put("collectTime", collection.getCreateTime()); // 前端需要的收藏时间字段
        
        // 添加类型名称
        String typeName = "其他";
        switch (collection.getTargetType()) {
            case 1:
                typeName = "帖子";
                break;
            case 2:
                typeName = "通知";
                break;
            case 3:
                typeName = "服务";
                break;
            case 4:
                typeName = "社区活动";
                break;
        }
        enhancedData.put("typeName", typeName);
        
        // 添加前端需要的字符串类型type
        String stringType = "other";
        switch (collection.getTargetType()) {
            case 1:
                stringType = "post";
                break;
            case 2:
                stringType = "notice";
                break;
            case 3:
                stringType = "service";
                break;
            case 4:
                stringType = "community";
                break;
        }
        enhancedData.put("type", stringType);
        
        // 获取原始内容的标题和描述
        String title = "收藏内容";
        String description = "收藏的内容详情...";
        
        switch (collection.getTargetType()) {
            case 1: // 帖子类型
                Post post = postService.getById(collection.getTargetId());
                if (post != null) {
                    title = post.getTitle();
                    description = post.getContent() != null ? post.getContent() : "";
                    if (description.length() > 100) {
                        description = description.substring(0, 100) + "...";
                    }
                }
                break;
            case 2: // 通知类型
                Notice notice = noticeService.getById(collection.getTargetId());
                if (notice != null && notice.getStatus() == 1) { // 只显示已发布的通知
                    title = notice.getTitle();
                    description = notice.getContent() != null ? notice.getContent() : "";
                    if (description.length() > 100) {
                        description = description.substring(0, 100) + "...";
                    }
                }
                break;
            case 3: // 服务类型
                ServiceInfo serviceInfo = serviceInfoService.getById(collection.getTargetId());
                if (serviceInfo != null) {
                    title = serviceInfo.getName();
                    description = serviceInfo.getDescription() != null ? serviceInfo.getDescription() : "";
                    if (description.length() > 100) {
                        description = description.substring(0, 100) + "...";
                    }
                }
                break;
            case 4: // 社区信息类型
                CommunityInfo communityInfo = communityInfoService.getById(collection.getTargetId());
                if (communityInfo != null && (communityInfo.getDeleted() == null || communityInfo.getDeleted() == 0)) {
                    title = communityInfo.getName() != null ? communityInfo.getName() : "社区信息";
                    description = communityInfo.getDescription() != null ? communityInfo.getDescription() : "";
                    if (description.length() > 100) {
                        description = description.substring(0, 100) + "...";
                    }
                }
                break;
        }
        
        enhancedData.put("title", title);
        enhancedData.put("description", description);
        
        return Result.success(enhancedData);
    }
    
    // 辅助方法：获取当前用户ID
    private Long getCurrentUserId() {
        try {
            // 从Security上下文中获取认证信息
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication != null && authentication.isAuthenticated() && !(authentication.getPrincipal() instanceof String && "anonymousUser".equals(authentication.getPrincipal()))) {
                // 处理不同类型的principal
                Object principal = authentication.getPrincipal();
                String username = null;
                
                if (principal instanceof String) {
                    // JwtAuthenticationFilter中设置的是String类型的用户名
                    username = (String) principal;
                } else if (principal instanceof org.springframework.security.core.userdetails.User) {
                    // 兼容UserDetails类型
                    username = ((org.springframework.security.core.userdetails.User) principal).getUsername();
                }
                
                if (username != null) {
                    // 通过用户名查询用户ID
                    com.comm.demo.entity.User user = userService.getByUsername(username);
                    if (user != null) {
                        return user.getId();
                    }
                }
            }
            
            // 如果无法获取用户ID，返回null
            return null;
        } catch (Exception e) {
            // 添加异常处理和日志记录
            System.err.println("获取当前用户ID失败: " + e.getMessage());
            // 在实际项目中应该使用日志框架记录异常
            // logger.error("获取当前用户ID失败", e);
            
            // 发生异常时返回null
            return null;
        }
    }
    
    // 辅助方法：将字符串类型转换为整数类型
    private Integer convertTypeToInteger(String type) {
        // 简单的类型映射，实际项目中可能需要更复杂的映射逻辑
        switch(type.toLowerCase()) {
            case "post":
                return 1;
            case "notice":
                return 2;
            case "service":
                return 3;
            case "community":
                return 4;
            default:
                return 0;
        }
    }

    // 切换收藏状态（收藏/取消收藏）
    @PostMapping("/toggle")
    public Result<?> toggleCollection(@RequestBody Map<String, Object> params) {
        // 从Token中获取当前用户ID（更安全的方式）
        Long userId = getCurrentUserId();
        if (userId == null) {
            return Result.error("请先登录");
        }
        
        // 从请求体中获取其他参数
        Long itemId = Long.valueOf(params.get("itemId").toString());
        Integer type = Integer.valueOf(params.get("type").toString());
        
        boolean success = collectionService.toggleCollection(userId, itemId, type);
        if (success) {
            // 操作成功后，检查最新的收藏状态
            boolean isFavorite = collectionService.isCollected(userId, itemId, type);
            Map<String, Boolean> resultMap = new HashMap<>();
            resultMap.put("isFavorite", isFavorite);
            return Result.success(resultMap);
        }
        return Result.error("操作失败");
    }

    // 删除收藏
    @DeleteMapping("/{id}")
    public Result<?> deleteCollection(@PathVariable Long id) {
        if (!isAdmin()) {
            Long userId = getCurrentUserId();
            if (userId == null) {
                return Result.unauthorized();
            }
            Collection collection = collectionService.getById(id);
            if (collection == null) {
                return Result.notFound();
            }
            if (collection.getUserId() == null || !collection.getUserId().equals(userId)) {
                return Result.forbidden();
            }
        }
        boolean success = collectionService.removeById(id);
        return success ? Result.success() : Result.error("删除失败");
    }
    
    /**
     * 测试接口，返回CollectionMapper2的注入状态
     */
    @GetMapping("/test-mapper")
    public Result<?> testMapper() {
        if (!isAdmin()) {
            return Result.forbidden();
        }
        if (collectionMapper2 != null) {
            return Result.success("CollectionMapper2注入成功！类型：" + collectionMapper2.getClass().getName());
        } else {
            return Result.error("CollectionMapper2注入失败！");
        }
    }
    
    /**
     * 获取收藏内容的原始信息（查看原文功能）
     */
    @GetMapping("/original-content")
    public Result<?> getOriginalContent(@RequestParam Long targetId, @RequestParam Integer targetType) {
        // 从Token中获取当前用户ID
        Long userId = getCurrentUserId();
        if (userId == null) {
            return Result.error("请先登录");
        }
        
        // 检查用户是否确实收藏了该内容
        boolean isCollected = collectionService.isCollected(userId, targetId, targetType);
        if (!isCollected) {
            return Result.error("您尚未收藏此内容");
        }
        
        // 根据不同的targetType获取不同类型的原始内容
        switch (targetType) {
            case 1: // 帖子类型
                Post post = postService.getById(targetId);
                if (post == null) {
                    return Result.notFound();
                }
                
                // 转换为Map格式返回，与PostController中的处理保持一致
                Map<String, Object> resultMap = new HashMap<>();
                resultMap.put("id", post.getId());
                resultMap.put("userId", post.getUserId());
                resultMap.put("title", post.getTitle());
                resultMap.put("content", post.getContent());
                resultMap.put("images", post.getImages());
                resultMap.put("viewCount", post.getViewCount());
                resultMap.put("likeCount", post.getLikeCount());
                resultMap.put("commentCount", post.getCommentCount());
                resultMap.put("categoryId", post.getCategoryId());
                resultMap.put("status", post.getStatus());
                resultMap.put("createTime", post.getCreateTime());
                resultMap.put("updateTime", post.getUpdateTime());
                
                // 增加帖子浏览量
                postService.incrementViewCount(targetId);
                
                return Result.success(resultMap);
            
            case 2: // 通知类型
                Notice notice = noticeService.getById(targetId);
                if (notice == null || notice.getDeleted() == 1) {
                    return Result.notFound();
                }
                if (!isAdmin() && (notice.getStatus() == null || notice.getStatus() != 1)) {
                    return Result.notFound();
                }
                if (notice.getPublisherId() != null) {
                    com.comm.demo.entity.User publisher = userService.getById(notice.getPublisherId());
                    notice.setPublisherName(publisher != null && publisher.getUsername() != null ? publisher.getUsername() : "-");
                } else {
                    notice.setPublisherName("-");
                }
                return Result.success(notice);
            
            case 3: // 服务类型
                ServiceInfo serviceInfo = serviceInfoService.getById(targetId);
                if (serviceInfo == null) {
                    return Result.notFound();
                }
                Map<String, Object> serviceMap = new HashMap<>();
                serviceMap.put("id", serviceInfo.getId());
                serviceMap.put("name", serviceInfo.getName());
                serviceMap.put("description", serviceInfo.getDescription());
                serviceMap.put("phone", serviceInfo.getPhone());
                serviceMap.put("categoryId", serviceInfo.getCategoryId());
                serviceMap.put("status", serviceInfo.getStatus());
                serviceMap.put("createTime", serviceInfo.getCreateTime());
                serviceMap.put("updateTime", serviceInfo.getUpdateTime());
                if (serviceInfo.getImageUrls() != null && !serviceInfo.getImageUrls().isEmpty()) {
                    serviceMap.put("imageUrls", Arrays.asList(serviceInfo.getImageUrls().split(",")));
                } else {
                    serviceMap.put("imageUrls", new ArrayList<>());
                }
                return Result.success(serviceMap);
            
            case 4: // 社区信息类型
                CommunityInfo communityInfo = communityInfoService.getById(targetId);
                if (communityInfo == null || communityInfo.getDeleted() == 1) {
                    return Result.notFound();
                }
                Map<String, Object> communityMap = new HashMap<>();
                communityMap.put("id", communityInfo.getId());
                communityMap.put("title", communityInfo.getName());
                communityMap.put("type", communityInfo.getType() != null && !communityInfo.getType().isEmpty() ? communityInfo.getType() : "other");
                communityMap.put("location", communityInfo.getAddress());
                communityMap.put("publishDate", communityInfo.getPublishDate());
                communityMap.put("content", communityInfo.getDescription());
                communityMap.put("coverImage", communityInfo.getCoverImage());
                communityMap.put("status", communityInfo.getStatus() == null || communityInfo.getStatus() == 1);
                communityMap.put("createTime", communityInfo.getCreateTime());
                communityMap.put("updateTime", communityInfo.getUpdateTime());
                if (communityInfo.getImages() != null && !communityInfo.getImages().isEmpty()) {
                    communityMap.put("imageUrls", Arrays.asList(communityInfo.getImages().split(",")));
                } else {
                    communityMap.put("imageUrls", new ArrayList<>());
                }
                return Result.success(communityMap);
            
            default:
                return Result.error("不支持的内容类型");
        }
    }
}
