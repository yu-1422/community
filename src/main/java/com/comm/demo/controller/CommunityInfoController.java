package com.comm.demo.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.comm.demo.entity.CommunityInfo;
import com.comm.demo.service.CommunityInfoService;
import com.comm.demo.util.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.time.LocalDate;
import java.time.LocalDateTime;

@RestController
@RequestMapping("/community-info")
public class CommunityInfoController {

    @Autowired
    private CommunityInfoService communityInfoService;

    private boolean isAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities() != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    // 获取当前社区信息
    @GetMapping("/current")
    public Result<?> getCurrentCommunityInfo() {
        CommunityInfo communityInfo = communityInfoService.getCurrentCommunityInfo();
        if (communityInfo == null) {
            return Result.notFound();
        }
        return Result.success(communityInfo);
    }

    // 获取社区信息列表（支持分页、搜索、筛选）
    @GetMapping("/list")
    public Result<?> getCommunityInfoList(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false, defaultValue = "publishDate") String orderBy,
            @RequestParam(required = false, defaultValue = "desc") String order) {
        // 创建分页对象
        Page<CommunityInfo> pageInfo = new Page<>(page, pageSize);
        
        // 构建查询条件
        QueryWrapper<CommunityInfo> queryWrapper = new QueryWrapper<>();
        // 显式添加逻辑删除条件，确保只查询未删除的记录
        queryWrapper.eq("deleted", 0);
        if (keyword != null && !keyword.isEmpty()) {
            queryWrapper.like("name", keyword).or().like("address", keyword);
        }
        if (type != null && !type.isEmpty()) {
            queryWrapper.eq("type", type);
        }
        if (status != null) {
            queryWrapper.eq("status", status);
        }
        
        // 添加排序，按照创建时间降序（最新在前，精确到秒）
        queryWrapper.orderByDesc("create_time");
        
        // 从数据库获取实际数据
        Page<CommunityInfo> communityPage = communityInfoService.page(pageInfo, queryWrapper);
        
        // 将数据转换为前端期望的格式
        List<Map<String, Object>> communityList = new ArrayList<>();
        
        for (CommunityInfo community : communityPage.getRecords()) {
            Map<String, Object> communityInfo = new HashMap<>();
            communityInfo.put("id", community.getId());
            communityInfo.put("title", community.getName()); // 将name转换为前端期望的title
            communityInfo.put("type", community.getType() != null && !community.getType().isEmpty() ? community.getType() : "other");
            communityInfo.put("location", community.getAddress()); // 将address转换为前端期望的location
            LocalDate publishDate = community.getPublishDate();
            if (publishDate == null && community.getCreateTime() != null) {
                publishDate = community.getCreateTime().toLocalDate();
            }
            communityInfo.put("publishDate", publishDate);
            communityInfo.put("status", community.getStatus() == null || community.getStatus() == 1);
            communityInfo.put("createTime", community.getCreateTime()); // 保持创建时间
            
            // 处理图片 URLs
            if (community.getImages() != null && !community.getImages().isEmpty()) {
                List<String> imageUrls = Arrays.asList(community.getImages().split(","));
                communityInfo.put("imageUrls", imageUrls);
            } else {
                communityInfo.put("imageUrls", new ArrayList<>());
            }
            
            communityList.add(communityInfo);
        }
        
        // 构建分页结果
        Page<Map<String, Object>> resultPage = new Page<>();
        resultPage.setCurrent(communityPage.getCurrent());
        resultPage.setSize(communityPage.getSize());
        resultPage.setTotal(communityPage.getTotal());
        resultPage.setRecords(communityList);
        
        return Result.success(resultPage);
    }

    // 获取社区信息详情
    @GetMapping("/{id}")
    public Result<?> getCommunityInfoById(@PathVariable Long id) {
        try {
            CommunityInfo community = communityInfoService.getById(id);
            if (community == null || community.getDeleted() == 1) {
                return Result.notFound();
            }

            // 将数据转换为前端期望的格式
            Map<String, Object> communityInfo = new HashMap<>();
            communityInfo.put("id", community.getId());
            communityInfo.put("title", community.getName()); // 将name转换为前端期望的title
            communityInfo.put("type", community.getType() != null && !community.getType().isEmpty() ? community.getType() : "other");
            communityInfo.put("location", community.getAddress()); // 将address转换为前端期望的location
            LocalDate publishDate = community.getPublishDate();
            if (publishDate == null && community.getCreateTime() != null) {
                publishDate = community.getCreateTime().toLocalDate();
            }
            communityInfo.put("publishDate", publishDate);
            communityInfo.put("content", community.getDescription()); // 将description转换为前端期望的content
            communityInfo.put("coverImage", community.getCoverImage()); // 封面图片
            communityInfo.put("status", community.getStatus() == null || community.getStatus() == 1);
            communityInfo.put("createTime", community.getCreateTime()); // 保持创建时间
            communityInfo.put("updateTime", community.getUpdateTime()); // 保持更新时间
            
            // 处理图片URLs
            if (community.getImages() != null && !community.getImages().isEmpty()) {
                List<String> imageUrls = Arrays.asList(community.getImages().split(","));
                communityInfo.put("imageUrls", imageUrls);
            } else {
                communityInfo.put("imageUrls", new ArrayList<>());
            }
            
            return Result.success(communityInfo);
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error("获取社区信息详情失败");
        }
    }

    // 更新社区信息
    @PutMapping
    public Result<?> updateCommunityInfo(@RequestBody Map<String, Object> communityData) {
        if (!isAdmin()) {
            return Result.forbidden();
        }
        try {
            // 从请求数据中获取ID
            Long id = Long.parseLong(communityData.get("id").toString());
            
            // 查询现有社区信息
            CommunityInfo communityInfo = communityInfoService.getById(id);
            if (communityInfo == null || communityInfo.getDeleted() == 1) {
                return Result.notFound();
            }
            
            // 转换并设置字段
            if (communityData.containsKey("title")) {
                communityInfo.setName(communityData.get("title").toString());
            }
            if (communityData.containsKey("type") && communityData.get("type") != null) {
                communityInfo.setType(communityData.get("type").toString());
            }
            if (communityData.containsKey("location")) {
                communityInfo.setAddress(communityData.get("location").toString());
            }
            if (communityData.containsKey("publishDate") && communityData.get("publishDate") != null) {
                Object publishDateObj = communityData.get("publishDate");
                LocalDate publishDate = null;
                if (publishDateObj instanceof String s && !s.isEmpty()) {
                    publishDate = LocalDate.parse(s);
                } else if (publishDateObj instanceof LocalDate ld) {
                    publishDate = ld;
                }
                if (publishDate != null) {
                    communityInfo.setPublishDate(publishDate);
                }
            }
            if (communityData.containsKey("content")) {
                communityInfo.setDescription(communityData.get("content").toString());
            }
            // 处理图片URLs
            if (communityData.containsKey("imageUrls")) {
                List<String> imageUrls = (List<String>) communityData.get("imageUrls");
                if (imageUrls != null && !imageUrls.isEmpty()) {
                    String images = String.join(",", imageUrls);
                    communityInfo.setImages(images);
                } else {
                    communityInfo.setImages(null);
                }
            }
            // 更新数据库
            communityInfo.setUpdateTime(LocalDateTime.now());
            boolean success = communityInfoService.updateById(communityInfo);
            return success ? Result.success() : Result.error("更新社区信息失败");
        } catch (Exception e) {
            System.err.println("更新社区信息失败: " + e.getMessage());
            e.printStackTrace();
            return Result.error("更新社区信息失败: " + e.getMessage());
        }
    }

    // 添加社区信息
    @PostMapping
    public Result<?> addCommunityInfo(@RequestBody Map<String, Object> communityData) {
        if (!isAdmin()) {
            return Result.forbidden();
        }
        try {
            // 创建新的CommunityInfo对象并转换字段
            CommunityInfo communityInfo = new CommunityInfo();
            
            // 转换并设置字段
            if (communityData.containsKey("title")) {
                communityInfo.setName(communityData.get("title").toString());
            }
            if (communityData.containsKey("type") && communityData.get("type") != null) {
                communityInfo.setType(communityData.get("type").toString());
            } else {
                communityInfo.setType("other");
            }
            if (communityData.containsKey("location")) {
                communityInfo.setAddress(communityData.get("location").toString());
            }
            if (communityData.containsKey("publishDate") && communityData.get("publishDate") != null) {
                Object publishDateObj = communityData.get("publishDate");
                LocalDate publishDate = null;
                if (publishDateObj instanceof String s && !s.isEmpty()) {
                    publishDate = LocalDate.parse(s);
                } else if (publishDateObj instanceof LocalDate ld) {
                    publishDate = ld;
                }
                communityInfo.setPublishDate(publishDate);
            }
            if (communityData.containsKey("content")) {
                communityInfo.setDescription(communityData.get("content").toString());
            }
            // 处理图片URLs
            if (communityData.containsKey("imageUrls")) {
                List<String> imageUrls = (List<String>) communityData.get("imageUrls");
                if (imageUrls != null && !imageUrls.isEmpty()) {
                    String images = String.join(",", imageUrls);
                    communityInfo.setImages(images);
                }
            }
            communityInfo.setStatus(1);
            communityInfo.setCreateTime(LocalDateTime.now());
            communityInfo.setUpdateTime(LocalDateTime.now());
            
            // 保存到数据库
            boolean success = communityInfoService.save(communityInfo);
            return success ? Result.success() : Result.error("添加社区信息失败");
        } catch (Exception e) {
            // 记录详细错误信息
            System.err.println("添加社区信息失败: " + e.getMessage());
            e.printStackTrace();
            return Result.error("添加社区信息失败: " + e.getMessage());
        }
    }

    // 删除社区信息（逻辑删除）
    @DeleteMapping("/{id}")
    public Result<?> deleteCommunityInfo(@PathVariable Long id) {
        if (!isAdmin()) {
            return Result.forbidden();
        }
        boolean success = communityInfoService.removeById(id);
        return success ? Result.success() : Result.error("删除社区信息失败");
    }
}
