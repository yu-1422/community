package com.comm.demo.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.comm.demo.entity.Comment;
import com.comm.demo.entity.Notification;
import com.comm.demo.entity.Post;
import com.comm.demo.entity.User;
import com.comm.demo.service.CommentService;
import com.comm.demo.service.NotificationService;
import com.comm.demo.service.PostService;
import com.comm.demo.service.UserService;
import com.comm.demo.util.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/comment")
public class CommentController {

    private static final Logger logger = LoggerFactory.getLogger(CommentController.class);
    
    @Autowired
    private CommentService commentService;
    
    @Autowired
    private UserService userService;
    
    @Autowired
    private PostService postService;

    @Autowired
    private NotificationService notificationService;

    private boolean isAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities() != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    private Long getCurrentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) {
            return null;
        }
        String username = auth.getName();
        if (username == null || username.isBlank()) {
            return null;
        }
        User user = userService.getByUsername(username);
        return user != null ? user.getId() : null;
    }


    // 获取帖子的评论列表
    @GetMapping("/list")
    public Result<?> getCommentList(@RequestParam Long postId,
                                   @RequestParam(defaultValue = "1") Integer pageNum,
                                   @RequestParam(defaultValue = "10") Integer pageSize) {
        // 首先获取所有评论（包括回复）
        Page<Comment> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<Comment> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(Comment::getPostId, postId);
        // 移除deleted字段条件，因为数据库表中不存在该列
        queryWrapper.orderByDesc(Comment::getCreateTime);
        Page<Comment> resultPage = commentService.page(page, queryWrapper);

        if (resultPage.getRecords() == null || resultPage.getRecords().isEmpty()) {
            Page<Map<String, Object>> emptyPage = new Page<>();
            emptyPage.setRecords(new ArrayList<>());
            emptyPage.setTotal(resultPage.getTotal());
            emptyPage.setCurrent(resultPage.getCurrent());
            emptyPage.setSize(resultPage.getSize());
            emptyPage.setPages(resultPage.getPages());
            return Result.success(emptyPage);
        }
        
        // 获取所有评论的userId
        List<Long> userIds = resultPage.getRecords().stream()
                .flatMap(comment -> {
                    List<Long> ids = new ArrayList<>();
                    if (comment.getUserId() != null) {
                        ids.add(comment.getUserId());
                    }
                    if (comment.getTargetUserId() != null) {
                        ids.add(comment.getTargetUserId());
                    }
                    return ids.stream();
                })
                .distinct()
                .collect(Collectors.toList());
        
        // 查询用户信息
        Map<Long, String> userNicknameMap = new HashMap<>();
        if (!userIds.isEmpty()) {
            List<User> users = userService.listByIds(userIds);
            userNicknameMap = users.stream()
                    .collect(Collectors.toMap(User::getId, User::getUsername));
        }
        
        // 将评论转换为Map，并构建嵌套结构
        // 1. 首先创建所有评论的Map
        Map<Long, Map<String, Object>> commentMapById = new HashMap<>();
        // 2. 先处理主评论（parentId为null或0的评论）
        List<Map<String, Object>> mainComments = new ArrayList<>();
        
        for (Comment comment : resultPage.getRecords()) {
            Map<String, Object> commentMap = new HashMap<>();
            commentMap.put("id", comment.getId());
            commentMap.put("postId", comment.getPostId());
            commentMap.put("userId", comment.getUserId());
            commentMap.put("content", comment.getContent());
            commentMap.put("parentId", comment.getParentId());
            commentMap.put("targetUserId", comment.getTargetUserId());
            commentMap.put("likeCount", comment.getLikeCount());
            commentMap.put("createTime", comment.getCreateTime());
            commentMap.put("updateTime", comment.getUpdateTime());
            commentMap.put("username", userNicknameMap.getOrDefault(comment.getUserId(), "未知用户"));
            commentMap.put("replies", new ArrayList<>()); // 初始化回复列表
            
            commentMapById.put(comment.getId(), commentMap);
            
            // 如果是主评论（没有父评论），添加到主评论列表
            if (comment.getParentId() == null || comment.getParentId() == 0) {
                mainComments.add(commentMap);
            }
        }
        
        // 3. 处理回复，将回复添加到对应的主评论中
        for (Comment comment : resultPage.getRecords()) {
            if (comment.getParentId() != null && comment.getParentId() != 0) {
                Map<String, Object> replyMap = commentMapById.get(comment.getId());
                Map<String, Object> parentCommentMap = commentMapById.get(comment.getParentId());
                
                if (replyMap != null && parentCommentMap != null) {
                    // 获取被回复者的用户名
                    Long targetUserId = comment.getTargetUserId();
                    if (targetUserId == null || targetUserId == 0) {
                        Comment parentComment = commentService.getById(comment.getParentId());
                        if (parentComment != null) {
                            targetUserId = parentComment.getUserId();
                        }
                    }
                    if (targetUserId != null && targetUserId != 0) {
                        String targetUsername = userNicknameMap.getOrDefault(targetUserId, "未知用户");
                        replyMap.put("targetUsername", targetUsername);
                        replyMap.put("targetUserId", targetUserId);
                    }
                    
                    // 将回复添加到父评论的回复列表中
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> replies = (List<Map<String, Object>>) parentCommentMap.get("replies");
                    replies.add(replyMap);
                }
            }
        }
        
        // 创建新的分页结果
        Page<Map<String, Object>> pageWithUserInfo = new Page<>();
        pageWithUserInfo.setRecords(mainComments);
        pageWithUserInfo.setTotal(resultPage.getTotal());
        pageWithUserInfo.setCurrent(resultPage.getCurrent());
        pageWithUserInfo.setSize(resultPage.getSize());
        pageWithUserInfo.setPages(resultPage.getPages());
        
        return Result.success(pageWithUserInfo);
    }

    // 获取评论详情
    @GetMapping("/{id}")
    public Result<?> getCommentById(@PathVariable Long id) {
        Comment comment = commentService.getById(id);
        if (comment == null) {
            return Result.notFound();
        }
        return Result.success(comment);
    }

    // 添加评论
    @PostMapping
    public Result<?> addComment(@RequestBody Comment comment) {
        comment.setLikeCount(0);
        
        // 从Security上下文中获取当前登录用户
        try {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication != null && authentication.isAuthenticated()) {
                // 获取当前登录用户信息（处理不同类型的principal）
                String currentUsername = null;
                
                if (authentication.getPrincipal() instanceof String) {
                    // JwtAuthenticationFilter中设置的是String类型的用户名
                    currentUsername = (String) authentication.getPrincipal();
                } else if (authentication.getPrincipal() instanceof UserDetails) {
                    // 兼容UserDetails类型
                    UserDetails userDetails = (UserDetails) authentication.getPrincipal();
                    currentUsername = userDetails.getUsername();
                }
                
                if (currentUsername != null) {
                    logger.info("当前登录用户: {}", currentUsername);
                    
                    // 根据用户名查询用户ID
                    LambdaQueryWrapper<User> userQuery = new LambdaQueryWrapper<>();
                    userQuery.eq(User::getUsername, currentUsername);
                    User user = userService.getOne(userQuery);
                    
                    if (user != null) {
                        comment.setUserId(user.getId());
                        logger.info("设置评论用户ID为: {}, 用户名: {}", user.getId(), currentUsername);
                    } else {
                        logger.error("无法找到用户: {}", currentUsername);
                        return Result.error("无法找到用户信息");
                    }
                } else {
                    logger.error("无法获取用户名");
                    return Result.error("请先登录");
                }
            } else {
                logger.error("用户未登录或认证信息无效");
                return Result.error("请先登录");
            }
        } catch (Exception e) {
            logger.error("获取当前用户信息异常: {}", e.getMessage());
            return Result.error("获取用户信息失败");
        }
        
        boolean success = commentService.save(comment);
        logger.info("评论保存结果: {}, 用户ID: {}", success, comment.getUserId());
        
        // 保存成功后，更新对应帖子的评论数
        if (success && comment.getPostId() != null) {
            boolean updateCommentCountSuccess = postService.incrementCommentCount(comment.getPostId());
            logger.info("更新帖子评论数结果: {}, 帖子ID: {}", updateCommentCountSuccess, comment.getPostId());

            // 发送通知
            try {
                // 1. 获取发送者（当前用户）
                Long senderId = comment.getUserId();
                User sender = userService.getById(senderId);
                String senderName = sender != null ? sender.getUsername() : "有人";

                // 2. 判断是回复评论还是回复帖子
                if (comment.getParentId() != null && comment.getParentId() != 0) {
                    // 回复评论
                    Comment parentComment = commentService.getById(comment.getParentId());
                    Long receiverId = comment.getTargetUserId();
                    if (receiverId == null || receiverId == 0) {
                        receiverId = parentComment != null ? parentComment.getUserId() : null;
                    }

                    if (receiverId != null && !receiverId.equals(senderId)) {
                        Notification notification = new Notification();
                        notification.setUserId(receiverId); // 接收者
                        notification.setSenderId(senderId);
                        notification.setTitle("收到新的评论回复");
                        notification.setContent(senderName + " 回复了你的评论: " + comment.getContent());
                        notification.setType(2); // 2是评论回复
                        notification.setTargetId(comment.getPostId());
                        notification.setReadStatus(0);
                        notificationService.save(notification);
                    }
                } else {
                    // 回复帖子
                    Post post = postService.getById(comment.getPostId());
                    // 只有当帖子存在，且不是自己回复自己时才发送通知
                    if (post != null && !post.getUserId().equals(senderId)) {
                        Notification notification = new Notification();
                        notification.setUserId(post.getUserId()); // 接收者
                        notification.setSenderId(senderId);
                        notification.setTitle("收到新的帖子评论");
                        notification.setContent(senderName + " 评论了你的帖子: " + comment.getContent());
                        notification.setType(3); // 3是帖子评论
                        notification.setTargetId(comment.getPostId());
                        notification.setReadStatus(0);
                        notificationService.save(notification);
                    }
                }
            } catch (Exception e) {
                logger.error("发送评论通知失败: {}", e.getMessage());
            }
            
            // 查询完整评论信息（包含用户信息）返回给前端
            Comment savedComment = commentService.getById(comment.getId());
            if (savedComment != null) {
                User user = userService.getById(savedComment.getUserId());
                if (user != null) {
                    // 创建包含用户名的响应对象
                    Map<String, Object> response = new HashMap<>();
                    response.put("id", savedComment.getId());
                    response.put("postId", savedComment.getPostId());
                    response.put("userId", savedComment.getUserId());
                    response.put("content", savedComment.getContent());
                    response.put("parentId", savedComment.getParentId());
                    response.put("targetUserId", savedComment.getTargetUserId());
                    response.put("likeCount", savedComment.getLikeCount());
                    response.put("createTime", savedComment.getCreateTime());
                    response.put("updateTime", savedComment.getUpdateTime());
                    response.put("username", user.getUsername());
                    return Result.success(response);
                }
            }
        }
        
        return Result.error("添加评论失败");
    }

    // 更新评论
    @PutMapping
    public Result<?> updateComment(@RequestBody Comment comment) {
        Long currentUserId = getCurrentUserId();
        if (currentUserId == null) {
            return Result.unauthorized();
        }
        if (comment == null || comment.getId() == null) {
            return Result.error("评论ID不能为空");
        }
        Comment existing = commentService.getById(comment.getId());
        if (existing == null) {
            return Result.notFound();
        }
        if (!isAdmin() && (existing.getUserId() == null || !existing.getUserId().equals(currentUserId))) {
            return Result.forbidden();
        }

        Comment update = new Comment();
        update.setId(existing.getId());
        update.setContent(comment.getContent());
        update.setUpdateTime(java.time.LocalDateTime.now());
        boolean success = commentService.updateById(update);
        return success ? Result.success() : Result.error("更新评论失败");
    }

    // 删除评论（逻辑删除）
    @DeleteMapping("/{id}")
    public Result<?> deleteComment(@PathVariable Long id) {
        // 先获取评论信息以获取postId
        Comment comment = commentService.getById(id);
        if (comment != null) {
            Long currentUserId = getCurrentUserId();
            if (currentUserId == null) {
                return Result.unauthorized();
            }
            if (!isAdmin() && (comment.getUserId() == null || !comment.getUserId().equals(currentUserId))) {
                return Result.forbidden();
            }
            boolean success = commentService.removeById(id);
            if (success && comment.getPostId() != null) {
                // 删除成功后，减少对应帖子的评论数
                postService.decrementCommentCount(comment.getPostId());
                logger.info("删除评论并更新帖子评论数成功，评论ID: {}, 帖子ID: {}", id, comment.getPostId());
            }
            return success ? Result.success() : Result.error("删除评论失败");
        }
        return Result.error("评论不存在");
    }

    // 点赞评论
    @PostMapping("/like")
    public Result<?> likeComment(@RequestBody Map<String, Object> params) {
        Long id = Long.valueOf(params.get("id").toString());
        boolean success = commentService.incrementLikeCount(id);
        return success ? Result.success() : Result.error("点赞失败");
    }

    // 取消点赞评论
    @PostMapping("/unlike")
    public Result<?> unlikeComment(@RequestBody Map<String, Object> params) {
        Long id = Long.valueOf(params.get("id").toString());
        boolean success = commentService.decrementLikeCount(id);
        return success ? Result.success() : Result.error("取消点赞失败");
    }
}
