package com.comm.demo.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.comm.demo.dto.ServiceApplyStatusUpdateDTO;
import com.comm.demo.entity.ServiceApply;
import com.comm.demo.entity.User;
import com.comm.demo.entity.ServiceCategory;
import com.comm.demo.entity.ServiceInfo;
import com.comm.demo.service.ServiceApplyService;
import com.comm.demo.service.ServiceCategoryService;
import com.comm.demo.service.ServiceInfoService;
import com.comm.demo.service.UserService;
import com.comm.demo.util.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/service-apply")
public class ServiceApplyController {

    @Autowired
    private ServiceApplyService serviceApplyService;
    
    @Autowired
    private ServiceInfoService serviceInfoService;
    
    @Autowired
    private ServiceCategoryService serviceCategoryService;

    @Autowired
    private UserService userService;

    // 获取所有服务申请列表（管理员使用）
    @GetMapping("/list")
    public Result<?> getServiceApplyList(String applyUserName,
                                           Integer status,
                                           Long serviceId,
                                           Long userId,
                                           @RequestParam(defaultValue = "1") Integer pageNum,
                                           @RequestParam(defaultValue = "10") Integer pageSize,
                                           @RequestParam(required = false) Boolean includeCompleted) {
        boolean admin = isAdmin();
        if (!admin) {
            Long safeUserId = getCurrentUserId();
            if (safeUserId == null) {
                return Result.unauthorized();
            }
            userId = safeUserId;
            applyUserName = null;
            includeCompleted = null;
        }
        LambdaQueryWrapper<ServiceApply> queryWrapper = new LambdaQueryWrapper<>();
        
        if (applyUserName != null && !applyUserName.isEmpty()) {
            queryWrapper.like(ServiceApply::getApplyUserName, applyUserName);
        }
        if (Boolean.TRUE.equals(includeCompleted)) {
            queryWrapper.in(ServiceApply::getStatus, 1, 3, 4);
        } else if (status != null) {
            queryWrapper.eq(ServiceApply::getStatus, status);
        }
        if (serviceId != null) {
            queryWrapper.eq(ServiceApply::getServiceId, serviceId);
        }
        if (userId != null) {
            queryWrapper.eq(ServiceApply::getUserId, userId);
        }
        
        queryWrapper.orderByDesc(ServiceApply::getCreateTime);
        Page<ServiceApply> page = new Page<>(pageNum, pageSize);
        Page<ServiceApply> resultPage = serviceApplyService.page(page, queryWrapper);
        List<ServiceApply> resultList = resultPage.getRecords();
        Set<Long> serviceIds = resultList.stream()
                .filter(item -> item.getServiceId() != null)
                .filter(item -> item.getServiceName() == null
                        || item.getServiceName().trim().isEmpty()
                        || item.getCategoryId() == null
                        || item.getCategoryName() == null
                        || item.getCategoryName().trim().isEmpty()
                        || item.getCost() == null)
                .map(ServiceApply::getServiceId)
                .collect(Collectors.toSet());
        
        if (!serviceIds.isEmpty()) {
            Map<Long, ServiceInfo> serviceMap = serviceInfoService.listByIds(serviceIds).stream()
                    .collect(Collectors.toMap(ServiceInfo::getId, Function.identity(), (a, b) -> a));
            
            Set<Integer> categoryIds = serviceMap.values().stream()
                    .map(ServiceInfo::getCategoryId)
                    .filter(id -> id != null)
                    .collect(Collectors.toSet());
            
            Map<Integer, String> categoryNameMap = categoryIds.isEmpty()
                    ? java.util.Collections.emptyMap()
                    : serviceCategoryService.listByIds(categoryIds).stream()
                    .collect(Collectors.toMap(ServiceCategory::getId, ServiceCategory::getName, (a, b) -> a));
            
            for (ServiceApply apply : resultList) {
                if (apply.getServiceId() == null) {
                    continue;
                }
                ServiceInfo serviceInfo = serviceMap.get(apply.getServiceId());
                if (serviceInfo == null) {
                    continue;
                }
                if (apply.getServiceName() == null || apply.getServiceName().trim().isEmpty()) {
                    apply.setServiceName(serviceInfo.getName());
                }
                if (apply.getCategoryId() == null) {
                    apply.setCategoryId(serviceInfo.getCategoryId());
                }
                if ((apply.getCategoryName() == null || apply.getCategoryName().trim().isEmpty()) && serviceInfo.getCategoryId() != null) {
                    apply.setCategoryName(categoryNameMap.get(serviceInfo.getCategoryId()));
                }
                if (apply.getCost() == null) {
                    apply.setCost(serviceInfo.getCost());
                }
            }
        }
        return Result.success(resultPage);
    }

    // 获取服务申请详情
    @GetMapping("/{id}")
    public Result<?> getServiceApplyById(@PathVariable Long id) {
        ServiceApply serviceApply = serviceApplyService.getById(id);
        if (serviceApply == null) {
            return Result.notFound();
        }
        boolean admin = isAdmin();
        if (!admin) {
            Long currentUserId = getCurrentUserId();
            if (currentUserId == null) {
                return Result.unauthorized();
            }
            if (serviceApply.getUserId() == null || !serviceApply.getUserId().equals(currentUserId)) {
                return Result.forbidden();
            }
        }
        if (serviceApply.getCost() == null && serviceApply.getServiceId() != null) {
            ServiceInfo serviceInfo = serviceInfoService.getById(serviceApply.getServiceId());
            if (serviceInfo != null) {
                serviceApply.setCost(serviceInfo.getCost());
            }
        }
        return Result.success(serviceApply);
    }

    // 更新服务申请状态
    @PutMapping("/{id}/status")
    public Result<?> updateServiceApplyStatus(@PathVariable Long id, @RequestBody ServiceApplyStatusUpdateDTO dto) {
        try {
            // 检查status参数是否存在
            if (dto.getStatus() == null) {
                return Result.error("更新服务申请状态失败：状态参数不能为空");
            }

            ServiceApply existing = serviceApplyService.getById(id);
            if (existing == null) {
                return Result.notFound();
            }

            Integer status = dto.getStatus();
            Long currentUserId = getCurrentUserId();
            boolean admin = isAdmin();

            if (status == 1 || status == 0 || status == 4 || status == 3) {
                if (!admin) {
                    return Result.forbidden();
                }
            } else if (status == 2) {
                if (currentUserId == null) {
                    return Result.unauthorized();
                }
                if (existing.getUserId() == null || !existing.getUserId().equals(currentUserId)) {
                    return Result.forbidden();
                }
                if (status == 2) {
                    if (existing.getStatus() == null || existing.getStatus() != 0) {
                        return Result.error("仅待处理的申请可取消");
                    }
                }
            }

            Long senderId = currentUserId;
            String remark = dto.getRemark();
            if (remark != null && remark.trim().isEmpty()) {
                remark = null;
            }
            boolean success = serviceApplyService.updateStatus(id, status, remark, senderId);
            if (!success) {
                return Result.error("更新服务申请状态失败：服务申请不存在或更新失败");
            }
            return Result.success(true);
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error("更新服务申请状态失败：" + e.getMessage());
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

    private boolean isAdmin() {
        return hasAuthority("ROLE_ADMIN");
    }

    private boolean hasAuthority(String authority) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null
                && auth.getAuthorities() != null
                && auth.getAuthorities().stream().anyMatch(a -> authority.equals(a.getAuthority()));
    }

    // 删除服务申请
    @DeleteMapping("/{id}")
    public Result<?> deleteServiceApply(@PathVariable Long id) {
        Long currentUserId = getCurrentUserId();
        if (currentUserId == null) {
            return Result.unauthorized();
        }
        boolean admin = isAdmin();
        if (!admin) {
            ServiceApply existing = serviceApplyService.getById(id);
            if (existing == null) {
                return Result.notFound();
            }
            if (existing.getUserId() == null || !existing.getUserId().equals(currentUserId)) {
                return Result.forbidden();
            }
        }
        boolean success = serviceApplyService.removeById(id);
        return success ? Result.success() : Result.error("删除服务申请失败");
    }

    // 用户支付服务费用
    @PostMapping("/{id}/pay")
    public Result<?> payServiceApply(@PathVariable Long id) {
        Long currentUserId = getCurrentUserId();
        if (currentUserId == null) {
            return Result.unauthorized();
        }
        try {
            boolean success = serviceApplyService.payServiceApply(id, currentUserId);
            if (success) {
                User user = userService.getById(currentUserId);
                Map<String, Object> data = new HashMap<>();
                data.put("balance", user != null ? user.getBalance() : null);
                return Result.success(data);
            } else {
                return Result.error("支付失败");
            }
        } catch (IllegalArgumentException e) {
            return Result.error(e.getMessage());
        } catch (IllegalStateException e) {
            return Result.error(e.getMessage());
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error("支付失败：" + e.getMessage());
        }
    }
}
