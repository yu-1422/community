package com.comm.demo.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.comm.demo.entity.Notification;
import com.comm.demo.entity.Notice;
import com.comm.demo.entity.User;
import com.comm.demo.mapper.NotificationMapper;
import com.comm.demo.mapper.UserMapper;
import com.comm.demo.service.NoticeService;
import com.comm.demo.util.Result;
import com.comm.demo.annotation.Log;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/notice")
public class NoticeController {

    @Autowired
    private NoticeService noticeService;
    
    @Autowired
    private NotificationMapper notificationMapper;
    
    @Autowired
    private UserMapper userMapper;

    private boolean isAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities() != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    private void fillPublisherNames(List<Notice> notices) {
        if (notices == null || notices.isEmpty()) {
            return;
        }
        Set<Long> publisherIds = notices.stream()
                .map(Notice::getPublisherId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (publisherIds.isEmpty()) {
            return;
        }
        Map<Long, User> userMap = userMapper.selectUsersByIdsIgnoreDeleted(publisherIds).stream()
                .collect(Collectors.toMap(User::getId, u -> u, (a, b) -> a));
        for (Notice notice : notices) {
            if (notice == null) {
                continue;
            }
            if (notice.getPublisherId() == null) {
                notice.setPublisherName("-");
                continue;
            }
            User u = userMap.get(notice.getPublisherId());
            if (u == null) {
                continue;
            }
            String username = u.getUsername();
            notice.setPublisherName(username != null && !username.isEmpty() ? username : "-");
        }
    }

    // 获取已发布的公告列表
    @GetMapping("/published")
    @Cacheable(
            cacheNames = "notice:published",
            key = "'type:' + (#type == null ? 'all' : #type) + ':pageNum:' + (#pageNum == null ? 'null' : #pageNum) + ':pageSize:' + (#pageSize == null ? 'null' : #pageSize) + ':keyword:' + (#keyword == null ? '' : #keyword)"
    )
    public Result<?> getPublishedNotices(@RequestParam(required = false) Integer type,
                                         @RequestParam(required = false) Integer pageNum,
                                         @RequestParam(required = false) Integer pageSize,
                                         @RequestParam(required = false) String keyword) {
        boolean usePagination = pageNum != null || pageSize != null || (keyword != null && !keyword.isEmpty());
        if (!usePagination) {
            List<Notice> notices = noticeService.getPublishedNotices(type);
            fillPublisherNames(notices);
            return Result.success(notices);
        }

        int safePageNum = pageNum != null ? pageNum : 1;
        int safePageSize = pageSize != null ? pageSize : 10;

        Page<Notice> page = new Page<>(safePageNum, safePageSize);
        LambdaQueryWrapper<Notice> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(Notice::getStatus, 1);
        queryWrapper.eq(Notice::getDeleted, 0);
        if (type != null) {
            queryWrapper.eq(Notice::getType, type);
        }
        if (keyword != null && !keyword.isEmpty()) {
            queryWrapper.and(wrapper -> wrapper
                    .like(Notice::getTitle, keyword)
                    .or().like(Notice::getContent, keyword));
        }
        queryWrapper.orderByDesc(Notice::getIsTop);
        queryWrapper.orderByDesc(Notice::getPublishTime);
        queryWrapper.orderByDesc(Notice::getId);
        Page<Notice> resultPage = noticeService.page(page, queryWrapper);
        fillPublisherNames(resultPage.getRecords());
        return Result.success(resultPage);
    }

    // 获取所有公告列表（包括未发布的）
    @GetMapping("/list")
    public Result<?> getNoticeList(@RequestParam(defaultValue = "1") Integer pageNum,
                                         @RequestParam(defaultValue = "10") Integer pageSize,
                                         @RequestParam(required = false) String title,
                                         @RequestParam(required = false) Integer type,
                                         @RequestParam(required = false) Integer status) {
        if (!isAdmin()) {
            return Result.error("无权访问：需要管理员权限");
        }
        Page<Notice> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<Notice> queryWrapper = new LambdaQueryWrapper<>();
        if (title != null && !title.isEmpty()) {
            queryWrapper.like(Notice::getTitle, title);
        }
        if (type != null) {
            queryWrapper.eq(Notice::getType, type);
        }
        if (status != null) {
            queryWrapper.eq(Notice::getStatus, status);
        }
        queryWrapper.eq(Notice::getDeleted, 0);
        queryWrapper.orderByDesc(Notice::getIsTop);
        queryWrapper.orderByDesc(Notice::getPublishTime);
        queryWrapper.orderByDesc(Notice::getCreateTime);
        queryWrapper.orderByDesc(Notice::getId);
        Page<Notice> resultPage = noticeService.page(page, queryWrapper);
        fillPublisherNames(resultPage.getRecords());
        return Result.success(resultPage);
    }

    // 获取公告详情
    @GetMapping("/{id}")
    @Cacheable(cacheNames = "notice:detail", key = "'id:' + #id", unless = "#result == null || #result.code != 200")
    public Result<?> getNoticeById(@PathVariable Long id) {
        Notice notice = noticeService.getById(id);
        if (notice == null || notice.getDeleted() == 1) {
            return Result.notFound();
        }
        
        // 填充发布人名称
        if (notice.getPublisherId() != null) {
            User user = userMapper.selectById(notice.getPublisherId());
            if (user != null) {
                notice.setPublisherName(user.getUsername());
            } else {
                notice.setPublisherName("-");
            }
        } else {
            notice.setPublisherName("-");
        }
        
        return Result.success(notice);
    }

    // 添加公告
    @Log("添加公告")
    @PostMapping
    @CacheEvict(cacheNames = {"notice:published", "notice:detail"}, allEntries = true)
    public Result<?> addNotice(@RequestBody Notice notice) {
        if (!isAdmin()) {
            return Result.error("无权操作：需要管理员权限");
        }
        Integer desiredStatus = notice.getStatus() == null ? 0 : notice.getStatus();
        notice.setStatus(0);
        boolean saved = noticeService.save(notice);
        if (!saved) {
            return Result.error("添加公告失败");
        }
        if (desiredStatus == 1) {
            Long publisherId = notice.getPublisherId() == null ? 1L : notice.getPublisherId();
            boolean published = noticeService.publishNotice(notice.getId(), publisherId);
            return published ? Result.success() : Result.error("发布公告失败");
        }
        return Result.success();
    }

    // 更新公告
    @Log("更新公告")
    @PutMapping
    @CacheEvict(cacheNames = {"notice:published", "notice:detail"}, allEntries = true)
    public Result<?> updateNotice(@RequestBody Notice notice) {
        if (!isAdmin()) {
            return Result.error("无权操作：需要管理员权限");
        }
        boolean success = noticeService.updateById(notice);
        return success ? Result.success() : Result.error("更新公告失败");
    }

    @Log("更新公告")
    @PutMapping("/{id}")
    @CacheEvict(cacheNames = {"notice:published", "notice:detail"}, allEntries = true)
    public Result<?> updateNoticeById(@PathVariable Long id, @RequestBody Notice notice) {
        if (!isAdmin()) {
            return Result.error("无权操作：需要管理员权限");
        }
        notice.setId(id);
        boolean success = noticeService.updateById(notice);
        return success ? Result.success() : Result.error("更新公告失败");
    }

    // 删除公告（逻辑删除）
    @Log("删除公告")
    @DeleteMapping("/{id}")
    @CacheEvict(cacheNames = {"notice:published", "notice:detail"}, allEntries = true)
    public Result<?> deleteNotice(@PathVariable Long id) {
        if (!isAdmin()) {
            return Result.error("无权操作：需要管理员权限");
        }

        Notice notice = noticeService.getById(id);
        if (notice == null || notice.getDeleted() == 1) {
            return Result.notFound();
        }

        boolean success = noticeService.removeById(id);
        if (!success) {
            return Result.error("删除公告失败");
        }

        if (notice.getContent() != null && !notice.getContent().isEmpty()) {
            QueryWrapper<Notification> deleteNotifications = new QueryWrapper<>();
            deleteNotifications.eq("type", 2);
            deleteNotifications.eq("content", notice.getContent());
            notificationMapper.delete(deleteNotifications);
        }

        return Result.success();
    }

    private List<Long> parseIds(Object raw) {
        List<Long> ids = new ArrayList<>();
        if (raw == null) {
            return ids;
        }
        if (raw instanceof List) {
            for (Object item : (List<?>) raw) {
                if (item == null) {
                    continue;
                }
                try {
                    ids.add(Long.valueOf(item.toString()));
                } catch (Exception ignored) {
                }
            }
            return ids;
        }
        String s = raw.toString();
        if (s == null || s.trim().isEmpty()) {
            return ids;
        }
        String[] parts = s.split(",");
        for (String part : parts) {
            if (part == null || part.trim().isEmpty()) {
                continue;
            }
            try {
                ids.add(Long.valueOf(part.trim()));
            } catch (Exception ignored) {
            }
        }
        return ids;
    }

    @Log("批量删除公告")
    @PostMapping("/bulk/delete")
    @CacheEvict(cacheNames = {"notice:published", "notice:detail"}, allEntries = true)
    public Result<?> bulkDeleteNotice(@RequestBody Map<String, Object> params) {
        if (!isAdmin()) {
            return Result.error("无权操作：需要管理员权限");
        }
        List<Long> ids = parseIds(params.get("ids"));
        if (ids == null || ids.isEmpty()) {
            return Result.error("ids不能为空");
        }

        List<Notice> notices = noticeService.listByIds(ids);
        List<String> contents = notices == null ? new ArrayList<>() : notices.stream()
                .filter(Objects::nonNull)
                .filter(n -> n.getDeleted() == null || n.getDeleted() == 0)
                .map(Notice::getContent)
                .filter(c -> c != null && !c.isEmpty())
                .distinct()
                .collect(Collectors.toList());

        boolean success = noticeService.removeByIds(ids);
        if (!success) {
            return Result.error("批量删除公告失败");
        }

        if (!contents.isEmpty()) {
            QueryWrapper<Notification> deleteNotifications = new QueryWrapper<>();
            deleteNotifications.eq("type", 2);
            deleteNotifications.in("content", contents);
            notificationMapper.delete(deleteNotifications);
        }

        return Result.success();
    }

    @Log("批量发布公告")
    @PutMapping("/bulk/publish")
    @CacheEvict(cacheNames = {"notice:published", "notice:detail"}, allEntries = true)
    public Result<?> bulkPublishNotice(@RequestBody Map<String, Object> params) {
        if (!isAdmin()) {
            return Result.error("无权操作：需要管理员权限");
        }
        List<Long> ids = parseIds(params.get("ids"));
        if (ids == null || ids.isEmpty()) {
            return Result.error("ids不能为空");
        }
        Long publisherId = params.containsKey("publisherId") && params.get("publisherId") != null
                ? Long.valueOf(params.get("publisherId").toString())
                : 1L;

        int failed = 0;
        for (Long id : ids) {
            if (id == null) {
                continue;
            }
            try {
                boolean ok = noticeService.publishNotice(id, publisherId);
                if (!ok) {
                    failed++;
                }
            } catch (Exception e) {
                failed++;
            }
        }
        return failed == 0 ? Result.success() : Result.error("批量发布公告失败，失败数量：" + failed);
    }

    @Log("批量更新公告状态")
    @PutMapping("/bulk/status")
    @CacheEvict(cacheNames = {"notice:published", "notice:detail"}, allEntries = true)
    public Result<?> bulkUpdateNoticeStatus(@RequestBody Map<String, Object> params) {
        if (!isAdmin()) {
            return Result.error("无权操作：需要管理员权限");
        }
        List<Long> ids = parseIds(params.get("ids"));
        if (ids == null || ids.isEmpty()) {
            return Result.error("ids不能为空");
        }
        if (!params.containsKey("status") || params.get("status") == null) {
            return Result.error("status不能为空");
        }
        Integer status = Integer.valueOf(params.get("status").toString());

        int failed = 0;
        for (Long id : ids) {
            if (id == null) {
                continue;
            }
            boolean ok = noticeService.updateNoticeStatus(id, status);
            if (!ok) {
                failed++;
            }
        }
        return failed == 0 ? Result.success() : Result.error("批量更新公告状态失败，失败数量：" + failed);
    }

    // 发布公告
    @Log("发布公告")
    @PutMapping("/publish")
    @CacheEvict(cacheNames = {"notice:published", "notice:detail"}, allEntries = true)
    public Result<?> publishNotice(@RequestBody Map<String, Object> params) {
        if (!isAdmin()) {
            return Result.error("无权操作：需要管理员权限");
        }
        Long id = Long.valueOf(params.get("id").toString());
        Long publisherId = params.containsKey("publisherId") ? Long.valueOf(params.get("publisherId").toString()) : null;
        boolean success = noticeService.publishNotice(id, publisherId);
        return success ? Result.success() : Result.error("发布公告失败");
    }

    // 更新公告状态
    @Log("更新公告状态")
    @PutMapping("/status")
    @CacheEvict(cacheNames = {"notice:published", "notice:detail"}, allEntries = true)
    public Result<?> updateNoticeStatus(@RequestBody Map<String, Object> params) {
        if (!isAdmin()) {
            return Result.error("无权操作：需要管理员权限");
        }
        Long id = Long.valueOf(params.get("id").toString());
        Integer status = Integer.valueOf(params.get("status").toString());
        boolean success = noticeService.updateNoticeStatus(id, status);
        return success ? Result.success() : Result.error("更新公告状态失败");
    }
}
