package com.comm.demo.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.comm.demo.entity.Post;
import com.comm.demo.entity.Repair;
import com.comm.demo.entity.ServiceInfo;
import com.comm.demo.service.*;
import com.comm.demo.util.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/stats")
public class SystemStatsController {

    @Autowired
    private UserService userService;

    @Autowired
    private ServiceInfoService serviceInfoService;

    @Autowired
    private PostService postService;

    @Autowired
    private RepairService repairService;

    @Autowired
    private ComplainSuggestionService complainSuggestionService;

    @Autowired
    private NoticeService noticeService;

    private boolean isAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities() != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    @GetMapping("/overview")
    public Result<?> getOverview() {
        if (!isAdmin()) {
            return Result.forbidden();
        }
        Map<String, Object> stats = new HashMap<>();
        
        // 基础数据统计
        stats.put("userCount", userService.count());
        
        // 便民服务只统计上架的(status=1)
        stats.put("serviceCount", serviceInfoService.count(new LambdaQueryWrapper<ServiceInfo>()
                .eq(ServiceInfo::getStatus, 1)));
                
        // 社区帖子只统计已发布的(status=1)
        stats.put("postCount", postService.count(new LambdaQueryWrapper<Post>()
                .eq(Post::getStatus, 1)));
                
        stats.put("repairCount", repairService.count());
        stats.put("complainCount", complainSuggestionService.count());
        stats.put("noticeCount", noticeService.count());
        
        return Result.success(stats);
    }

    /**
     * 获取最近7天的业务趋势数据
     */
    @GetMapping("/trend")
    public Result<?> getTrend() {
        if (!isAdmin()) {
            return Result.forbidden();
        }
        Map<String, Object> result = new HashMap<>();
        List<String> dates = new ArrayList<>();
        List<Long> postTrends = new ArrayList<>();
        List<Long> repairTrends = new ArrayList<>();

        LocalDate now = LocalDate.now();
        for (int i = 6; i >= 0; i--) {
            LocalDate date = now.minusDays(i);
            dates.add(date.toString());
            
            LocalDateTime startOfDay = date.atStartOfDay();
            LocalDateTime endOfDay = date.plusDays(1).atStartOfDay();
            
            // 查询当天的帖子数量
            long postCount = postService.count(new LambdaQueryWrapper<Post>()
                .ge(Post::getCreateTime, startOfDay)
                .lt(Post::getCreateTime, endOfDay));
            postTrends.add(postCount);
            
            // 查询当天的报修数量
            long repairCount = repairService.count(new LambdaQueryWrapper<Repair>()
                .ge(Repair::getCreateTime, startOfDay)
                .lt(Repair::getCreateTime, endOfDay));
            repairTrends.add(repairCount);
        }

        result.put("dates", dates);
        result.put("postTrends", postTrends);
        result.put("repairTrends", repairTrends);
        
        return Result.success(result);
    }
}
