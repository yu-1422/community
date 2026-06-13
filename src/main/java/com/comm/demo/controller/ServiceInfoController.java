package com.comm.demo.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.comm.demo.entity.Notification;
import com.comm.demo.entity.ServiceInfo;
import com.comm.demo.entity.ServiceApply;
import com.comm.demo.service.ServiceInfoService;
import com.comm.demo.service.ServiceApplyService;
import com.comm.demo.service.UserService;
import com.comm.demo.service.NotificationService;
import com.comm.demo.util.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
import java.util.HashMap;
import java.math.BigDecimal;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import com.comm.demo.entity.User;
import com.comm.demo.entity.ServiceCategory;
import com.comm.demo.service.ServiceCategoryService;
import java.util.List;
import java.util.ArrayList;
import java.util.Arrays;
import java.time.LocalDateTime;

@RestController
@RequestMapping("/service-info")
public class ServiceInfoController {

    @Autowired
    private ServiceInfoService serviceInfoService;
    
    @Autowired
    private ServiceApplyService serviceApplyService;
    
    @Autowired
    private UserService userService;

    @Autowired
    private ServiceCategoryService serviceCategoryService;

    @Autowired
    private NotificationService notificationService;

    private boolean isAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities() != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    // 获取服务分类
    @GetMapping("/categories")
    public Result<?> getCategories() {
        List<ServiceCategory> categories = serviceCategoryService.lambdaQuery()
                .orderByAsc(ServiceCategory::getSortOrder)
                .list();
        List<ServiceCategory> filtered = new ArrayList<>();
        boolean hasResident = false;
        ServiceCategory repairCategory = null;
        for (ServiceCategory category : categories) {
            if ("家政服务".equals(category.getName())) {
                filtered.add(category);
            } else if ("居民服务".equals(category.getName())) {
                filtered.add(category);
                hasResident = true;
            } else if ("维修服务".equals(category.getName())) {
                repairCategory = category;
            }
        }
        if (!hasResident && repairCategory != null) {
            repairCategory.setName("居民服务");
            filtered.add(repairCategory);
        }
        return Result.success(filtered);
    }

    // 获取便民服务列表
    @GetMapping("/list")
    public Result<?> getServiceInfoList(@RequestParam(defaultValue = "1") Integer pageNum,
                                              @RequestParam(defaultValue = "10") Integer pageSize,
                                              String name,
                                              Integer status,
                                              @RequestParam(required = false) Integer categoryId) {
        Page<ServiceInfo> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<ServiceInfo> queryWrapper = new LambdaQueryWrapper<>();
        if (name != null && !name.isEmpty()) {
            queryWrapper.like(ServiceInfo::getName, name);
        }
        if (status != null) {
            queryWrapper.eq(ServiceInfo::getStatus, status);
        }
        if (categoryId != null) {
            queryWrapper.eq(ServiceInfo::getCategoryId, categoryId);
        }
        queryWrapper.orderByDesc(ServiceInfo::getCreateTime);
        Page<ServiceInfo> resultPage = serviceInfoService.page(page, queryWrapper);
        
        // 转换图片URL
        List<Map<String, Object>> convertedRecords = new ArrayList<>();
        for (ServiceInfo info : resultPage.getRecords()) {
            convertedRecords.add(convertServiceInfoToMap(info));
        }
        
        Page<Map<String, Object>> result = new Page<>();
        result.setRecords(convertedRecords);
        result.setTotal(resultPage.getTotal());
        result.setSize(resultPage.getSize());
        result.setCurrent(resultPage.getCurrent());
        result.setPages(resultPage.getPages());
        
        return Result.success(result);
    }

    // 获取便民服务详情
    @GetMapping("/{id}")
    public Result<?> getServiceInfoById(@PathVariable Long id) {
        ServiceInfo serviceInfo = serviceInfoService.getById(id);
        if (serviceInfo == null) {
            return Result.notFound();
        }
        return Result.success(convertServiceInfoToMap(serviceInfo));
    }

    // 辅助方法：转换ServiceInfo为Map，处理图片URL数组
    private Map<String, Object> convertServiceInfoToMap(ServiceInfo info) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", info.getId());
        map.put("name", info.getName());
        map.put("description", info.getDescription());
        map.put("phone", info.getPhone());
        map.put("categoryId", info.getCategoryId());
        map.put("cost", info.getCost());
        map.put("status", info.getStatus());
        map.put("createTime", info.getCreateTime());
        map.put("updateTime", info.getUpdateTime());
        
        if (info.getImageUrls() != null && !info.getImageUrls().isEmpty()) {
            String[] parts = info.getImageUrls().split(",");
            List<String> urls = new ArrayList<>();
            for (String part : parts) {
                if (part == null) {
                    continue;
                }
                String v = part.trim();
                if (v.isEmpty()) {
                    continue;
                }
                if (!v.startsWith("/api/upload/") && !v.startsWith("http://") && !v.startsWith("https://") && !v.startsWith("/")) {
                    v = "/api/upload/" + v;
                }
                urls.add(v);
            }
            map.put("imageUrls", urls);
        } else {
            map.put("imageUrls", new ArrayList<>());
        }
        return map;
    }

    // 添加便民服务
    @PostMapping
    public Result<?> addServiceInfo(@RequestBody Map<String, Object> infoMap) {
        if (!isAdmin()) {
            return Result.forbidden();
        }
        ServiceInfo serviceInfo = mapToServiceInfo(infoMap);
        serviceInfo.setStatus(1); // 默认为启用状态
        if (serviceInfo.getCreateTime() == null) {
            serviceInfo.setCreateTime(LocalDateTime.now());
        }
        serviceInfo.setUpdateTime(LocalDateTime.now());
        boolean success = serviceInfoService.save(serviceInfo);
        return success ? Result.success() : Result.error("添加便民服务失败");
    }

    // 更新便民服务
    @PutMapping("/{id}")
    public Result<?> updateServiceInfo(@PathVariable Long id, @RequestBody Map<String, Object> infoMap) {
        if (!isAdmin()) {
            return Result.forbidden();
        }
        infoMap.put("id", id);
        ServiceInfo serviceInfo = mapToServiceInfo(infoMap);
        serviceInfo.setUpdateTime(LocalDateTime.now());
        boolean success = serviceInfoService.updateById(serviceInfo);
        return success ? Result.success() : Result.error("更新便民服务失败");
    }
    
    // 辅助方法：Map转换为ServiceInfo
    private ServiceInfo mapToServiceInfo(Map<String, Object> map) {
        ServiceInfo info = new ServiceInfo();
        if (map.get("id") != null) {
            info.setId(Long.valueOf(map.get("id").toString()));
        }
        Object name = map.get("name");
        if (name != null) {
            info.setName(name.toString());
        }
        Object description = map.get("description");
        if (description != null) {
            info.setDescription(description.toString());
        }
        Object phone = map.get("phone");
        if (phone != null) {
            info.setPhone(phone.toString());
        }
        Object categoryId = map.get("categoryId");
        if (categoryId != null) {
            info.setCategoryId(Integer.valueOf(categoryId.toString()));
        }
        Object status = map.get("status");
        if (status != null) {
            info.setStatus(Integer.valueOf(status.toString()));
        }

        Object costValue = map.get("cost");
        if (costValue != null && !costValue.toString().trim().isEmpty()) {
            info.setCost(new BigDecimal(costValue.toString().trim()));
        }
        
        Object imageUrls = map.get("imageUrls");
        if (imageUrls == null) {
            imageUrls = map.get("image_urls");
        }
        if (imageUrls instanceof List) {
            List<?> list = (List<?>) imageUrls;
            List<String> urls = new ArrayList<>();
            for (Object item : list) {
                if (item == null) {
                    continue;
                }
                String v = item.toString().trim();
                if (!v.isEmpty()) {
                    urls.add(v);
                }
            }
            info.setImageUrls(String.join(",", urls));
        } else if (imageUrls instanceof String) {
            String v = ((String) imageUrls).trim();
            info.setImageUrls(v.isEmpty() ? null : v);
        }
        
        return info;
    }

    // 删除便民服务（逻辑删除）
    @DeleteMapping("/{id}")
    public Result<?> deleteServiceInfo(@PathVariable Long id) {
        if (!isAdmin()) {
            return Result.forbidden();
        }
        ServiceInfo serviceInfo = serviceInfoService.getById(id);
        boolean success = serviceInfoService.removeById(id);
        if (!success) {
            return Result.error("删除便民服务失败");
        }
        if (serviceInfo != null) {
            String title = "服务已下架：" + serviceInfo.getName();
            String content = "你申请的服务已下架，如需协助可联系管理员。";
            List<ServiceApply> applies = serviceApplyService.lambdaQuery()
                    .eq(ServiceApply::getServiceId, id)
                    .list();
            Long senderId = getCurrentUserId();
            List<Notification> notifications = new ArrayList<>();
            for (ServiceApply apply : applies) {
                Long receiverId = apply.getUserId();
                if (receiverId == null || (senderId != null && senderId.equals(receiverId))) {
                    continue;
                }
                Notification notification = new Notification();
                notification.setUserId(receiverId);
                notification.setSenderId(senderId);
                notification.setTitle(title);
                notification.setContent(content);
                notification.setType(1);
                notification.setReadStatus(0);
                notification.setCreateTime(LocalDateTime.now());
                notification.setUpdateTime(LocalDateTime.now());
                notifications.add(notification);
            }
            if (!notifications.isEmpty()) {
                notificationService.saveBatch(notifications);
            }
        }
        return Result.success();
    }

    // 更新便民服务状态
    @PutMapping("/status")
    public Result<?> updateServiceStatus(@RequestBody Map<String, Object> params) {
        if (!isAdmin()) {
            return Result.forbidden();
        }
        Long id = Long.valueOf(params.get("id").toString());
        Integer status = Integer.valueOf(params.get("status").toString());
        boolean success = serviceInfoService.updateServiceStatus(id, status);
        return success ? Result.success() : Result.error("更新状态失败");
    }
    
    // 服务申请
    @PostMapping("/apply")
    public Result<?> applyService(@RequestBody Map<String, Object> params) {
        try {
            // 获取当前登录用户
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            String username = authentication.getName();
            User user = userService.getByUsername(username);
            
            if (user == null) {
                return Result.error("用户不存在");
            }
            
            Long serviceId = Long.valueOf(params.get("id").toString());
            String appointmentTime = params.get("appointmentTime") == null ? null : params.get("appointmentTime").toString();
            String buildingNo = params.get("buildingNo") == null ? null : params.get("buildingNo").toString();
            String floorNo = params.get("floorNo") == null ? null : params.get("floorNo").toString();
            String roomNo = params.get("roomNo") == null ? null : params.get("roomNo").toString();
            String building = params.get("building") == null ? null : params.get("building").toString();
            String unit = params.get("unit") == null ? null : params.get("unit").toString();
            String houseNumber = params.get("houseNumber") == null ? null : params.get("houseNumber").toString();
            String serviceFloor = params.get("serviceFloor") == null ? null : params.get("serviceFloor").toString();
            
            // 检查服务是否存在
            ServiceInfo serviceInfo = serviceInfoService.getById(serviceId);
            if (serviceInfo == null) {
                return Result.notFound();
            }
            BigDecimal cost = serviceInfo.getCost();
            
            // 创建申请记录
            ServiceApply serviceApply = new ServiceApply();
            serviceApply.setServiceId(serviceId);
            serviceApply.setServiceName(serviceInfo.getName());
            serviceApply.setCategoryId(serviceInfo.getCategoryId());
            if (serviceInfo.getCategoryId() != null) {
                ServiceCategory category = serviceCategoryService.getById(serviceInfo.getCategoryId());
                if (category != null) {
                    serviceApply.setCategoryName(category.getName());
                }
            }
            serviceApply.setUserId(user.getId());
            serviceApply.setApplyUserName(user.getUsername());
            serviceApply.setContactName(user.getUsername());
            serviceApply.setContactPhone(user.getPhone());

            String b = building != null && !building.trim().isEmpty() ? building.trim() : (buildingNo != null ? buildingNo.trim() : null);
            String u = unit != null && !unit.trim().isEmpty() ? unit.trim() : (floorNo != null ? floorNo.trim() : null);
            String hn = houseNumber != null && !houseNumber.trim().isEmpty() ? houseNumber.trim() : (roomNo != null ? roomNo.trim() : null);
            String locationText = null;
            if (b != null && !b.isEmpty() && u != null && !u.isEmpty() && hn != null && !hn.isEmpty()) {
                locationText = b + "栋" + u + "层" + hn + "号";
            } else if (serviceFloor != null && !serviceFloor.trim().isEmpty()) {
                locationText = serviceFloor.trim() + "层";
            }
            String address = user.getAddress();
            if (locationText != null && !locationText.trim().isEmpty()) {
                if (address != null && !address.trim().isEmpty()) {
                    address = address + "（" + locationText.trim() + "）";
                } else {
                    address = locationText.trim();
                }
            }
            serviceApply.setContactAddress(address);
            StringBuilder content = new StringBuilder();
            content.append("用户预约").append(serviceInfo.getName()).append("服务");
            if (appointmentTime != null && !appointmentTime.trim().isEmpty()) {
                content.append("，预约时间：").append(appointmentTime.trim());
            }
            if (locationText != null && !locationText.trim().isEmpty()) {
                content.append("，地址：").append(locationText.trim());
            }
            serviceApply.setApplyContent(content.toString());
            serviceApply.setCost(cost);
            
            boolean success = serviceApplyService.saveServiceApply(serviceApply);
            if (success) {
                List<User> admins = userService.lambdaQuery().eq(User::getRole, 1).list();
                String title = "新服务申请：" + serviceInfo.getName();
                StringBuilder noticeContent = new StringBuilder();
                noticeContent.append("申请人：").append(user.getUsername() != null ? user.getUsername() : "用户");
                if (appointmentTime != null && !appointmentTime.trim().isEmpty()) {
                    noticeContent.append("，预约时间：").append(appointmentTime.trim());
                }
                if (locationText != null && !locationText.trim().isEmpty()) {
                    noticeContent.append("，地址：").append(locationText.trim());
                }
                List<Notification> notifications = new ArrayList<>();
                for (User admin : admins) {
                    if (admin == null || admin.getId() == null) {
                        continue;
                    }
                    if (admin.getId().equals(user.getId())) {
                        continue;
                    }
                    Notification notification = new Notification();
                    notification.setUserId(admin.getId());
                    notification.setSenderId(user.getId());
                    notification.setTitle(title);
                    notification.setContent(noticeContent.toString());
                    notification.setType(1);
                    notification.setReadStatus(0);
                    notification.setCreateTime(LocalDateTime.now());
                    notification.setUpdateTime(LocalDateTime.now());
                    notifications.add(notification);
                }
                if (!notifications.isEmpty()) {
                    notificationService.saveBatch(notifications);
                }
            }
            return success ? Result.success() : Result.error("服务申请失败");
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error("服务申请失败：" + e.getMessage());
        }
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
}
