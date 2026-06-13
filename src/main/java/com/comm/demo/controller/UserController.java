package com.comm.demo.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.comm.demo.entity.User;
import com.comm.demo.service.UserService;
import com.comm.demo.util.Result;
import com.comm.demo.annotation.Log;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.Map;
import java.util.List;

@RestController
@RequestMapping("/user")
public class UserController {

    private static final Logger logger = LoggerFactory.getLogger(UserController.class);

    @Autowired
    private UserService userService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private boolean isAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities() != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    private String getCurrentUsername() {
        try {
            Object principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();
            if (principal instanceof String) {
                String v = (String) principal;
                return "anonymousUser".equals(v) ? null : v;
            }
            if (principal instanceof org.springframework.security.core.userdetails.User) {
                return ((org.springframework.security.core.userdetails.User) principal).getUsername();
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    private Long getCurrentUserId() {
        String username = getCurrentUsername();
        if (username == null || username.isBlank()) {
            return null;
        }
        User user = userService.getByUsername(username);
        return user != null ? user.getId() : null;
    }

    private static Integer tryParseInt(String value) {
        if (value == null) return null;
        String v = value.trim();
        if (v.isEmpty()) return null;
        try {
            return Integer.parseInt(v);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static Comparator<String> numericStringComparator() {
        return (a, b) -> {
            Integer ia = tryParseInt(a);
            Integer ib = tryParseInt(b);
            if (ia != null && ib != null && !ia.equals(ib)) {
                return ia.compareTo(ib);
            }
            return String.valueOf(a).compareTo(String.valueOf(b));
        };
    }

    // 获取用户列表
    @GetMapping("/list")
    public Result<?> getUserList(@RequestParam(defaultValue = "1") Integer pageNum,
                                         @RequestParam(defaultValue = "10") Integer pageSize,
                                         @RequestParam(required = false) String username,
                                         @RequestParam(required = false) Integer page,
                                         @RequestParam(required = false) Integer size,
                                         @RequestParam(required = false) String keyword,
                                         @RequestParam(required = false) Integer role,
                                         @RequestParam(required = false) String userRole) {
        
        // 允许非管理员查询维修人员列表(role=2)，但不能查询其他用户
        boolean isQueryingWorkers = false;
        
        // 兼容不同的角色参数名
        Integer actualRole = role;
        if (actualRole == null && userRole != null && !userRole.isEmpty()) {
            try {
                actualRole = Integer.parseInt(userRole);
            } catch (NumberFormatException ignored) {}
        }
        
        if (actualRole != null && actualRole == 2) {
            isQueryingWorkers = true;
        }
        
        if (!isAdmin() && !isQueryingWorkers) {
            return Result.forbidden();
        }
        
        // 优先级：page/size > pageNum/pageSize
        Integer actualPageNum = page != null ? page : pageNum;
        Integer actualPageSize = size != null ? size : pageSize;
        
        // 优先级：keyword > username
        String actualUsername = keyword != null ? keyword : username;
        
        Page<User> pageInfo = new Page<>(actualPageNum, actualPageSize);
        LambdaQueryWrapper<User> queryWrapper = new LambdaQueryWrapper<>();
        
        if (actualUsername != null && !actualUsername.isEmpty()) {
            queryWrapper.like(User::getUsername, actualUsername);
        }
        
        if (actualRole != null) {
            queryWrapper.eq(User::getRole, actualRole);
        }

        queryWrapper.orderByDesc(User::getCreateTime);
        
        Page<User> userPage = userService.page(pageInfo, queryWrapper);
        if (userPage != null && userPage.getRecords() != null) {
            for (User user : userPage.getRecords()) {
                if (user != null) {
                    user.setPassword(null);
                }
            }
        }
        return Result.success(userPage);
    }

    // 获取用户详情
    @GetMapping("/{id}")
    public Result<?> getUserById(@PathVariable Long id) {
        User user = userService.getById(id);
        if (user == null) {
            return Result.notFound();
        }
        
        // 权限检查：
        // 1. 管理员可以查看任何人
        // 2. 用户可以查看自己
        // 3. 如果查询的是维修人员(role=2)，则允许任何人查看（用于显示维修单处理人）
        if (!isAdmin()) {
            Long currentUserId = getCurrentUserId();
            boolean isSelf = currentUserId != null && currentUserId.equals(id);
            // 注意：Integer类型的比较不能直接用 ==
            boolean isWorker = user.getRole() != null && user.getRole().equals(2);
            
            if (!isSelf && !isWorker) {
                return Result.forbidden();
            }
        }
        
        user.setPassword(null);
        return Result.success(user);
    }

    // 添加用户
    @Log("添加用户")
    @PostMapping
    @CacheEvict(cacheNames = "user:byUsername:v3", allEntries = true)
    public Result<?> addUser(@RequestBody User user) {
        if (!isAdmin()) {
            return Result.forbidden();
        }
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        if (user.getBalance() == null) {
            user.setBalance(BigDecimal.ZERO);
        }
        user.setAddress("邻里汇小区");
        boolean success = userService.save(user);
        return success ? Result.success() : Result.error("添加用户失败");
    }

    // 更新用户
    @Log("更新用户信息")
    @PutMapping
    @CacheEvict(cacheNames = "user:byUsername:v3", allEntries = true)
    public Result<?> updateUser(@RequestBody User user) {
        if (!isAdmin()) {
            return Result.forbidden();
        }
        boolean success = userService.updateUserInfo(user);
        return success ? Result.success() : Result.error("更新用户失败");
    }

    // 删除用户（逻辑删除）
    @Log("删除用户")
    @DeleteMapping("/{id}")
    @CacheEvict(cacheNames = "user:byUsername:v3", allEntries = true)
    public Result<?> deleteUser(@PathVariable Long id) {
        if (!isAdmin()) {
            return Result.forbidden();
        }
        boolean success = userService.removeById(id);
        return success ? Result.success() : Result.error("删除用户失败");
    }

    // 更新用户状态
    @Log("更新用户状态")
    @PutMapping("/{id}/status")
    @CacheEvict(cacheNames = "user:byUsername:v3", allEntries = true)
    public Result<?> updateUserStatus(@PathVariable Long id, @RequestBody Map<String, Object> params) {
        if (!isAdmin()) {
            return Result.forbidden();
        }
        Integer status = Integer.valueOf(params.get("status").toString());
        User user = new User();
        user.setId(id);
        user.setStatus(status);
        boolean success = userService.updateById(user);
        return success ? Result.success() : Result.error("更新状态失败");
    }

    // 更新密码
    @Log("修改密码")
    @PutMapping("/password")
    @CacheEvict(cacheNames = "user:byUsername:v3", allEntries = true)
    public Result<?> updatePassword(@RequestBody Map<String, Object> params) {
        Long id = null;
        if (isAdmin()) {
            id = Long.valueOf(params.get("id").toString());
        } else {
            id = getCurrentUserId();
        }
        if (id == null) {
            return Result.unauthorized();
        }
        String oldPassword = params.get("oldPassword").toString();
        String newPassword = params.get("newPassword").toString();
        boolean success = userService.updatePassword(id, oldPassword, newPassword);
        return success ? Result.success() : Result.error("更新密码失败");
    }

    // 获取当前登录用户信息
    @GetMapping("/current")
    public Result<?> getCurrentUser() {
        try {
            // 从Security上下文中获取当前用户
            Object principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();
            String username = null;
            
            // 处理不同类型的principal
            if (principal instanceof String) {
                // JwtAuthenticationFilter中设置的是String类型的用户名
                username = (String) principal;
            } else if (principal instanceof org.springframework.security.core.userdetails.User) {
                // 兼容可能的其他认证方式
                username = ((org.springframework.security.core.userdetails.User) principal).getUsername();
            }
            
            if (username != null) {
                User user = userService.getByUsername(username);
                if (user != null) {
                    // 不返回密码信息
                    user.setPassword(null);
                    return Result.success(user);
                }
            }
            return Result.notFound();
        } catch (Exception e) {
            logger.error("获取当前用户信息失败: " + e.getMessage());
            return Result.error("获取用户信息失败");
        }
    }
    
    /**
     * 更新个人信息
     * 允许用户更新昵称、电话、邮箱、头像、地址等个人信息
     */
    @Log("更新个人信息")
    @PutMapping("/profile")
    @CacheEvict(cacheNames = "user:byUsername:v3", allEntries = true)
    public Result<?> updateProfile(@RequestBody User userProfile) {
        try {
            // 从Security上下文中获取当前用户
            Object principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();
            String username = null;
            
            // 处理不同类型的principal
            if (principal instanceof String) {
                username = (String) principal;
            } else if (principal instanceof org.springframework.security.core.userdetails.User) {
                username = ((org.springframework.security.core.userdetails.User) principal).getUsername();
            }
            
            if (username == null) {
                return Result.unauthorized();
            }
            
            // 获取当前用户的完整信息
            User currentUser = userService.getByUsername(username);
            if (currentUser == null) {
                return Result.notFound();
            }
            
            // 只允许更新个人信息字段，不允许更新用户名、密码、角色和状态
            if (userProfile.getNickname() != null) {
                currentUser.setNickname(userProfile.getNickname());
            }
            if (userProfile.getPhone() != null) {
                currentUser.setPhone(userProfile.getPhone());
            }
            if (userProfile.getEmail() != null) {
                currentUser.setEmail(userProfile.getEmail());
            }
            if (userProfile.getAvatar() != null) {
                currentUser.setAvatar(userProfile.getAvatar());
            }
            if (userProfile.getAddress() != null) {
                currentUser.setAddress(userProfile.getAddress());
            }
            
            // 调用服务层更新用户信息
            boolean success = userService.updateById(currentUser);
            if (success) {
                // 返回更新后的用户信息（不包含密码）
                currentUser.setPassword(null);
                return Result.success(currentUser);
            } else {
                return Result.error("更新个人信息失败");
            }
        } catch (Exception e) {
            logger.error("更新个人信息失败: " + e.getMessage());
            return Result.error("更新个人信息失败");
        }
    }

    @Log("余额充值")
    @PutMapping("/recharge")
    @CacheEvict(cacheNames = "user:byUsername:v3", allEntries = true)
    public Result<?> rechargeBalance(@RequestBody Map<String, Object> params) {
        String username = getCurrentUsername();
        if (username == null || username.isBlank()) {
            return Result.unauthorized();
        }

        User currentUser = userService.getByUsername(username);
        if (currentUser == null || currentUser.getId() == null) {
            return Result.notFound();
        }

        Object amountObj = params == null ? null : params.get("amount");
        if (amountObj == null || amountObj.toString().trim().isEmpty()) {
            return Result.error("充值金额不能为空");
        }

        BigDecimal amount;
        try {
            amount = new BigDecimal(amountObj.toString().trim()).setScale(2, RoundingMode.HALF_UP);
        } catch (Exception e) {
            return Result.error("充值金额格式不正确");
        }

        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            return Result.error("充值金额必须大于0");
        }

        if (amount.compareTo(new BigDecimal("1000000.00")) > 0) {
            return Result.error("充值金额过大");
        }

        int updated = jdbcTemplate.update(
                "UPDATE `user` SET `balance` = IFNULL(`balance`, 0) + ? WHERE `id` = ? AND (`deleted` = 0 OR `deleted` IS NULL)",
                amount,
                currentUser.getId()
        );
        if (updated <= 0) {
            return Result.error("充值失败");
        }

        User refreshed = userService.getById(currentUser.getId());
        if (refreshed != null) {
            refreshed.setPassword(null);
        }
        return Result.success(refreshed);
    }

    @Log("设置用户房屋信息")
    @PutMapping("/{id}/house")
    @CacheEvict(cacheNames = "user:byUsername:v3", allEntries = true)
    public Result<?> updateUserHouse(@PathVariable Long id, @RequestBody Map<String, Object> params) {
        if (!isAdmin()) {
            return Result.forbidden();
        }
        User user = userService.getById(id);
        if (user == null) {
            return Result.notFound();
        }

        if (params.containsKey("building")) {
            Object v = params.get("building");
            user.setBuilding(v == null ? null : v.toString());
        }
        if (params.containsKey("unit")) {
            Object v = params.get("unit");
            user.setUnit(v == null ? null : v.toString());
        }
        if (params.containsKey("houseNumber")) {
            Object v = params.get("houseNumber");
            user.setHouseNumber(v == null ? null : v.toString());
        }

        boolean success = userService.updateById(user);
        if (!success) {
            return Result.error("设置房屋信息失败");
        }
        user.setPassword(null);
        return Result.success(user);
    }

    @GetMapping("/house-options/buildings")
    public Result<?> listHouseBuildings() {
        List<String> buildings = jdbcTemplate.queryForList(
                "SELECT DISTINCT TRIM(building) AS b FROM `house` WHERE deleted=0 AND status=1 AND building IS NOT NULL AND TRIM(building) <> ''",
                String.class
        );
        buildings = buildings.stream()
                .map(v -> v == null ? "" : v.trim())
                .filter(v -> !v.isEmpty())
                .distinct()
                .sorted(numericStringComparator())
                .toList();
        return Result.success(buildings);
    }

    @GetMapping("/house-options/units")
    public Result<?> listHouseUnits(@RequestParam String building) {
        String b = building == null ? null : building.trim();
        if (b == null || b.isEmpty()) {
            return Result.success(List.of());
        }
        List<String> units = jdbcTemplate.queryForList(
                "SELECT DISTINCT TRIM(`unit`) AS u FROM `house` WHERE deleted=0 AND status=1 AND TRIM(building)=? AND `unit` IS NOT NULL AND TRIM(`unit`) <> ''",
                String.class,
                b
        );
        units = units.stream()
                .map(v -> v == null ? "" : v.trim())
                .filter(v -> !v.isEmpty())
                .distinct()
                .sorted(numericStringComparator())
                .toList();
        return Result.success(units);
    }

    @GetMapping("/house-options/house-numbers")
    public Result<?> listHouseNumbers(@RequestParam String building, @RequestParam String unit) {
        String b = building == null ? null : building.trim();
        String u = unit == null ? null : unit.trim();
        if (b == null || b.isEmpty() || u == null || u.isEmpty()) {
            return Result.success(List.of());
        }
        List<String> houseNumbers = jdbcTemplate.queryForList(
                "SELECT DISTINCT TRIM(house_number) AS hn FROM `house` WHERE deleted=0 AND status=1 AND TRIM(building)=? AND TRIM(`unit`)=? AND house_number IS NOT NULL AND TRIM(house_number) <> ''",
                String.class,
                b,
                u
        );
        houseNumbers = houseNumbers.stream()
                .map(v -> v == null ? "" : v.trim())
                .filter(v -> !v.isEmpty())
                .distinct()
                .sorted(numericStringComparator())
                .toList();
        return Result.success(houseNumbers);
    }
}
