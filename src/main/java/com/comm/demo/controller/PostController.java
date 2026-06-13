package com.comm.demo.controller;

import com.comm.demo.annotation.Log;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.comm.demo.entity.Post;
import com.comm.demo.entity.PostCategory;
import com.comm.demo.entity.User;
import com.comm.demo.mapper.UserMapper;
import com.comm.demo.service.PostService;
import com.comm.demo.service.PostCategoryService;
import com.comm.demo.service.UserService;
import com.comm.demo.util.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/post")
public class PostController {

    @Autowired
    private PostService postService;

    @Autowired
    private PostCategoryService postCategoryService;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    // 获取帖子列表
    @GetMapping("/list")
    @Cacheable(
            cacheNames = "post:list",
            key = "'page:' + (#page != null ? #page : #pageNum) + ':size:' + #pageSize + ':title:' + (#title == null ? '' : #title) + ':content:' + (#content == null ? '' : #content) + ':userId:' + (#userId == null ? 'null' : #userId) + ':status:' + (#status == null ? 'null' : #status) + ':keyword:' + (#keyword == null ? '' : #keyword) + ':categoryId:' + (#categoryId == null ? 'null' : #categoryId)"
    )
    public Result<?> getPostList(@RequestParam(defaultValue = "1") Integer pageNum,
                                       @RequestParam(defaultValue = "10") Integer pageSize,
                                       String title,
                                       String content,
                                       Long userId,
                                       Integer status,
                                       // 兼容前端传递的参数
                                       @RequestParam(required = false) Integer page,
                                       @RequestParam(required = false) String keyword,
                                       @RequestParam(required = false) Long categoryId) {
        // 如果前端传递了page参数，优先使用page
        Integer actualPageNum = page != null ? page : pageNum;
        Page<Post> postPage = new Page<>(actualPageNum, pageSize);
        LambdaQueryWrapper<Post> queryWrapper = new LambdaQueryWrapper<>();
        // 如果有keyword参数，同时搜索标题和内容
        if (keyword != null && !keyword.isEmpty()) {
            queryWrapper.and(wrapper -> wrapper
                .like(Post::getTitle, keyword)
                .or().like(Post::getContent, keyword)
            );
        } else {
            // 否则使用原来的title和content参数
            if (title != null && !title.isEmpty()) {
                queryWrapper.like(Post::getTitle, title);
            }
            if (content != null && !content.isEmpty()) {
                queryWrapper.like(Post::getContent, content);
            }
        }
        if (userId != null) {
            queryWrapper.eq(Post::getUserId, userId);
        }
        if (status != null) {
            queryWrapper.eq(Post::getStatus, status);
        }
        // 添加分类筛选
        if (categoryId != null) {
            queryWrapper.eq(Post::getCategoryId, categoryId);
        }
        queryWrapper.orderByDesc(Post::getCreateTime);
        Page<Post> resultPage = postService.page(postPage, queryWrapper);
        
        // 收集用户ID并查询用户信息
        Set<Long> userIds = resultPage.getRecords().stream()
                .map(Post::getUserId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        
        Map<Long, String> userMap = new HashMap<>();
        if (!userIds.isEmpty()) {
            List<User> users = userMapper.selectBatchIds(userIds);
            for (User u : users) {
                userMap.put(u.getId(), u.getUsername());
            }
        }
        
        // 转换每个帖子的图片URL字符串为数组
        List<Map<String, Object>> convertedRecords = new ArrayList<>();
        for (Post post : resultPage.getRecords()) {
            Map<String, Object> map = convertPostToMap(post);
            // 填充发布者信息
            if (post.getUserId() != null) {
                String username = userMap.getOrDefault(post.getUserId(), "匿名");
                map.put("publisherName", username);
                map.put("author", username);
            } else {
                map.put("publisherName", "匿名");
                map.put("author", "匿名");
            }
            convertedRecords.add(map);
        }
        
        // 创建新的Page对象，保持分页信息不变
        Page<Map<String, Object>> result = new Page<>();
        result.setRecords(convertedRecords);
        result.setTotal(resultPage.getTotal());
        result.setSize(resultPage.getSize());
        result.setCurrent(resultPage.getCurrent());
        result.setPages(resultPage.getPages());
        
        return Result.success(result);
    }
    
    // 辅助方法：将Post对象转换为Map，处理图片URL数组
    private Map<String, Object> convertPostToMap(Post post) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", post.getId());
        map.put("userId", post.getUserId());
        map.put("title", post.getTitle());
        map.put("content", post.getContent());
        map.put("viewCount", post.getViewCount());
        map.put("likeCount", post.getLikeCount());
        map.put("commentCount", post.getCommentCount());
        map.put("categoryId", post.getCategoryId());
        map.put("status", post.getStatus());
        // 将LocalDateTime转换为ISO 8601格式的字符串，以便前端正确解析
        if (post.getCreateTime() != null) {
            map.put("createTime", post.getCreateTime().toString());
        } else if (post.getUpdateTime() != null) {
            // 如果createTime为null但updateTime不为null，使用updateTime作为createTime的值
            map.put("createTime", post.getUpdateTime().toString());
        } else {
            // 如果两者都为null，使用当前时间作为默认值
            map.put("createTime", LocalDateTime.now().toString());
        }
        if (post.getUpdateTime() != null) {
            map.put("updateTime", post.getUpdateTime().toString());
        }
        
        // 处理图片URLs
        if (post.getImages() != null && !post.getImages().isEmpty()) {
            String[] imageUrls = post.getImages().split(",");
            List<String> formattedUrls = new ArrayList<>();
            
            for (String url : imageUrls) {
                // 确保URL以/api/upload/开头，避免路径问题
                if (!url.startsWith("/api/upload/")) {
                    // 检查是否已经包含文件名而不是完整路径
                    if (url.contains(".")) {
                        formattedUrls.add("/api/upload/" + url);
                    } else {
                        formattedUrls.add(url);
                    }
                } else {
                    formattedUrls.add(url);
                }
            }
            
            map.put("imageUrls", formattedUrls);
        } else {
            map.put("imageUrls", new ArrayList<>());
        }
        
        return map;
    }

    // 获取帖子详情
    @GetMapping("/{id}")
    public Result<?> getPostById(@PathVariable Long id) {
        Post post = postService.getById(id);
        if (post == null) {
            return Result.notFound();
        }
        // 增加浏览量
        postService.incrementViewCount(id);
        
        // 转换图片URL字符串为数组
        Map<String, Object> resultMap = convertPostToMap(post);
        
        // 填充发布者信息
        if (post.getUserId() != null) {
             User user = userMapper.selectById(post.getUserId());
             String username = (user != null) ? user.getUsername() : "匿名";
             resultMap.put("publisherName", username);
             resultMap.put("author", username);
        } else {
             resultMap.put("publisherName", "匿名");
             resultMap.put("author", "匿名");
        }
        
        return Result.success(resultMap);
    }

    // 添加帖子
    @Log("发布帖子")
    @PostMapping
    @CacheEvict(cacheNames = "post:list", allEntries = true)
    public Result<?> addPost(@RequestBody Map<String, Object> postMap) {
        Post post = new Post();
        
        // 从map中提取基本信息
        post.setTitle((String) postMap.get("title"));
        post.setContent((String) postMap.get("content"));
        Long currentUserId = getCurrentUserId();
        if (currentUserId == null) {
            return Result.unauthorized();
        }
        post.setUserId(currentUserId);
        post.setStatus(1); // 默认为发布状态
        post.setViewCount(0);
        post.setLikeCount(0);
        post.setCommentCount(0);
        post.setCreateTime(LocalDateTime.now());
        post.setUpdateTime(LocalDateTime.now());
        post.setDeleted(0);
        
        // 处理是否置顶和热门
        if (postMap.get("isTop") != null) {
            Object isTopObj = postMap.get("isTop");
            if (isTopObj instanceof Boolean) {
                post.setIsTop((Boolean) isTopObj);
            } else {
                post.setIsTop(Boolean.parseBoolean(isTopObj.toString()));
            }
        } else {
            post.setIsTop(false);
        }
        
        if (postMap.get("isHot") != null) {
            Object isHotObj = postMap.get("isHot");
            if (isHotObj instanceof Boolean) {
                post.setIsHot((Boolean) isHotObj);
            } else {
                post.setIsHot(Boolean.parseBoolean(isHotObj.toString()));
            }
        } else {
            post.setIsHot(false);
        }
        
        // 处理分类ID
        if (postMap.get("categoryId") != null) {
            // 处理前端可能传递的字符串类型ID
            Object categoryIdObj = postMap.get("categoryId");
            if (categoryIdObj instanceof String) {
                post.setCategoryId(Integer.parseInt((String) categoryIdObj));
            } else if (categoryIdObj instanceof Number) {
                post.setCategoryId(((Number) categoryIdObj).intValue());
            } else {
                post.setCategoryId((Integer) categoryIdObj);
            }
        }
        
        // 处理图片URLs，将数组转换为逗号分隔的字符串
        if (postMap.get("imageUrls") != null) {
            List<String> imageUrls = (List<String>) postMap.get("imageUrls");
            if (imageUrls != null && !imageUrls.isEmpty()) {
                post.setImages(String.join(",", imageUrls));
            }
        }
        
        boolean success = postService.save(post);
        return success ? Result.success() : Result.error("发布帖子失败");
    }

    // 更新帖子
    @Log("更新帖子")
    @PutMapping("/{id}")
    @CacheEvict(cacheNames = "post:list", allEntries = true)
    public Result<?> updatePost(@PathVariable Long id, @RequestBody Post post) {
        Long currentUserId = getCurrentUserId();
        if (currentUserId == null) {
            return Result.unauthorized();
        }
        Post existing = postService.getById(id);
        if (existing == null) {
            return Result.notFound();
        }
        boolean isAdmin = isAdminUser();
        if (!isAdmin && (existing.getUserId() == null || !existing.getUserId().equals(currentUserId))) {
            return Result.forbidden();
        }

        post.setId(id);
        post.setUserId(existing.getUserId());
        post.setStatus(existing.getStatus());
        post.setIsTop(existing.getIsTop());
        post.setIsHot(existing.getIsHot());
        post.setViewCount(existing.getViewCount());
        post.setLikeCount(existing.getLikeCount());
        post.setCommentCount(existing.getCommentCount());
        post.setDeleted(existing.getDeleted());
        post.setCreateTime(existing.getCreateTime());
        post.setUpdateTime(java.time.LocalDateTime.now());
        if (post.getTitle() == null) {
            post.setTitle(existing.getTitle());
        }
        if (post.getContent() == null) {
            post.setContent(existing.getContent());
        }
        if (post.getCategoryId() == null) {
            post.setCategoryId(existing.getCategoryId());
        }
        if (post.getImages() == null) {
            post.setImages(existing.getImages());
        }

        boolean success = postService.updateById(post);
        return success ? Result.success() : Result.error("更新帖子失败");
    }

    // 删除帖子（逻辑删除）
    @Log("删除帖子")
    @DeleteMapping("/{id}")
    @CacheEvict(cacheNames = "post:list", allEntries = true)
    public Result<?> deletePost(@PathVariable Long id) {
        Long currentUserId = getCurrentUserId();
        if (currentUserId == null) {
            return Result.unauthorized();
        }
        Post post = postService.getById(id);
        if (post == null) {
            return Result.notFound();
        }
        boolean isAdmin = isAdminUser();
        if (!isAdmin && (post.getUserId() == null || !post.getUserId().equals(currentUserId))) {
            return Result.forbidden();
        }
        boolean success = postService.removeById(id);
        return success ? Result.success() : Result.error("删除帖子失败");
    }

    // 更新帖子状态
    @Log("更新帖子状态")
    @PutMapping("/{id}/status")
    @CacheEvict(cacheNames = "post:list", allEntries = true)
    public Result<?> updatePostStatus(@PathVariable Long id, @RequestBody Map<String, Object> params) {
        if (!isAdminUser()) {
            return Result.forbidden();
        }
        Integer status = Integer.valueOf(params.get("status").toString());
        boolean success = postService.updatePostStatus(id, status);
        return success ? Result.success() : Result.error("更新状态失败");
    }

    // 点赞帖子
    @PutMapping("/{id}/like")
    @CacheEvict(cacheNames = "post:list", allEntries = true)
    public Result<?> likePost(@PathVariable Long id) {
        Long userId = getCurrentUserId();
        if (userId == null) {
            return Result.unauthorized();
        }
        Post post = postService.getById(id);
        if (post == null) {
            return Result.notFound();
        }
        String key = postLikeKey(id);
        Long added = stringRedisTemplate.opsForSet().add(key, userId.toString());
        boolean changed = added != null && added > 0;
        if (changed) {
            postService.incrementLikeCount(id);
            post = postService.getById(id);
        }
        Map<String, Object> data = new HashMap<>();
        data.put("isLiked", true);
        data.put("changed", changed);
        data.put("likeCount", post != null ? post.getLikeCount() : null);
        return Result.success(data);
    }

    // 取消点赞帖子
    @PutMapping("/{id}/unlike")
    @CacheEvict(cacheNames = "post:list", allEntries = true)
    public Result<?> unlikePost(@PathVariable Long id) {
        Long userId = getCurrentUserId();
        if (userId == null) {
            return Result.unauthorized();
        }
        Post post = postService.getById(id);
        if (post == null) {
            return Result.notFound();
        }
        String key = postLikeKey(id);
        Long removed = stringRedisTemplate.opsForSet().remove(key, userId.toString());
        boolean changed = removed != null && removed > 0;
        if (changed) {
            postService.decrementLikeCount(id);
            post = postService.getById(id);
        }
        Map<String, Object> data = new HashMap<>();
        data.put("isLiked", false);
        data.put("changed", changed);
        data.put("likeCount", post != null ? post.getLikeCount() : null);
        return Result.success(data);
    }
    
    // 检查用户是否已点赞帖子
    @GetMapping("/{id}/check-like")
    public Result<?> checkLike(@PathVariable Long id) {
        Long userId = getCurrentUserId();
        Map<String, Boolean> result = new HashMap<>();
        
        if (userId == null) {
            result.put("isLiked", false);
            return Result.success(result);
        }
        Boolean member = stringRedisTemplate.opsForSet().isMember(postLikeKey(id), userId.toString());
        result.put("isLiked", Boolean.TRUE.equals(member));
        return Result.success(result);
    }

    // 获取帖子分类列表
    @GetMapping("/categories")
    public Result<?> getCategories() {
        // 从数据库查询分类列表，按排序字段排序
        List<PostCategory> categories = postCategoryService.lambdaQuery()
                .orderByAsc(PostCategory::getSortOrder)
                .list();
        return Result.success(categories);
    }
    
    @Autowired
    private UserService userService;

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
                    username = (String) principal;
                } else if (principal instanceof org.springframework.security.core.userdetails.User) {
                    username = ((org.springframework.security.core.userdetails.User) principal).getUsername();
                }
                
                if (username != null) {
                    com.comm.demo.entity.User user = userService.getByUsername(username);
                    if (user != null) {
                        return user.getId();
                    }
                }
            }
            return null;
        } catch (Exception e) {
            System.err.println("获取当前用户ID失败: " + e.getMessage());
            return null;
        }
    }

    private String postLikeKey(Long postId) {
        return "post:like:" + postId;
    }

    private boolean isAdminUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities() != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }
}
