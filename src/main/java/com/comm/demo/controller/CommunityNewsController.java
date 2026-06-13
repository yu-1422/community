package com.comm.demo.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.comm.demo.entity.CommunityNews;
import com.comm.demo.service.CommunityNewsService;
import com.comm.demo.util.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/community-news")
public class CommunityNewsController {

    @Autowired
    private CommunityNewsService communityNewsService;

    private boolean isAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities() != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    // 获取社区新闻/活动列表（支持分页、搜索、筛选）
    @GetMapping("/list")
    public Result<?> getCommunityNewsList(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String type) {
        // 创建分页对象
        Page<CommunityNews> pageInfo = new Page<>(page, pageSize);
        LambdaQueryWrapper<CommunityNews> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(CommunityNews::getDeleted, 0);
        if (keyword != null && !keyword.isEmpty()) {
            queryWrapper.and(wrapper -> wrapper
                    .like(CommunityNews::getTitle, keyword)
                    .or()
                    .like(CommunityNews::getContent, keyword));
        }
        if (type != null && !type.isEmpty()) {
            queryWrapper.eq(CommunityNews::getType, type);
        }
        queryWrapper.orderByDesc(CommunityNews::getCreateTime);

        Page<CommunityNews> resultPage = communityNewsService.page(pageInfo, queryWrapper);
        
        return Result.success(resultPage);
    }

    // 获取社区新闻/活动详情
    @GetMapping("/{id}")
    public Result<?> getCommunityNewsById(@PathVariable Long id) {
        CommunityNews communityNews = communityNewsService.getById(id);
        if (communityNews == null || communityNews.getDeleted() == 1) {
            return Result.notFound();
        }
        return Result.success(communityNews);
    }

    // 添加社区新闻/活动
    @PostMapping
    public Result<?> addCommunityNews(@RequestBody CommunityNews communityNews) {
        if (!isAdmin()) {
            return Result.forbidden();
        }
        boolean success = communityNewsService.save(communityNews);
        return success ? Result.success("添加成功") : Result.error("添加失败");
    }

    // 更新社区新闻/活动
    @PutMapping
    public Result<?> updateCommunityNews(@RequestBody CommunityNews communityNews) {
        if (!isAdmin()) {
            return Result.forbidden();
        }
        boolean success = communityNewsService.updateById(communityNews);
        return success ? Result.success("更新成功") : Result.error("更新失败");
    }

    // 删除社区新闻/活动
    @DeleteMapping("/{id}")
    public Result<?> deleteCommunityNews(@PathVariable Long id) {
        if (!isAdmin()) {
            return Result.forbidden();
        }
        boolean success = communityNewsService.removeById(id);
        return success ? Result.success("删除成功") : Result.error("删除失败");
    }
}
