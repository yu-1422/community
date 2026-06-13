package com.comm.demo.controller;

import com.alibaba.excel.EasyExcel;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.comm.demo.annotation.Log;
import com.comm.demo.entity.Repair;
import com.comm.demo.entity.User;
import com.comm.demo.mapper.RepairMapper;
import com.comm.demo.service.RepairService;
import com.comm.demo.service.UserService;
import com.comm.demo.util.Result;
import com.comm.demo.vo.RepairExcelVO;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/repair")
public class RepairController {

    @Autowired
    private RepairService repairService;

    @Autowired
    private UserService userService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private RepairMapper repairMapper;

    private boolean hasAuthority(String authority) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null
                && auth.getAuthorities() != null
                && auth.getAuthorities().stream().anyMatch(a -> authority.equals(a.getAuthority()));
    }

    private boolean isAdmin() {
        return hasAuthority("ROLE_ADMIN");
    }

    private boolean isRepairman() {
        return hasAuthority("ROLE_REPAIRMAN");
    }

    private Long getCurrentUserId() {
        try {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication == null || !authentication.isAuthenticated()) {
                return null;
            }

            Object principal = authentication.getPrincipal();
            String username = null;

            if (principal instanceof String) {
                username = (String) principal;
            } else if (principal instanceof org.springframework.security.core.userdetails.User) {
                username = ((org.springframework.security.core.userdetails.User) principal).getUsername();
            }

            if (username == null || username.isEmpty() || "anonymousUser".equals(username)) {
                return null;
            }

            com.comm.demo.entity.User user = userService.getByUsername(username);
            return user != null ? user.getId() : null;
        } catch (Exception e) {
            return null;
        }
    }

    // 获取报修列表
    @Log("查询报修列表")
    @GetMapping("/list")
    public Result<?> getRepairList(@RequestParam(defaultValue = "1") Integer pageNum,
                                         @RequestParam(defaultValue = "10") Integer pageSize,
                                         String keyword,
                                         Integer type,
                                         Integer status,
                                         Boolean includeDeleted,
                                         Long userId,
                                         Long handlerId) {
        Long effectiveUserId = userId;
        boolean admin = isAdmin();
        if (!admin && !isRepairman()) {
            Long currentUserId = getCurrentUserId();
            if (currentUserId == null) {
                return Result.unauthorized();
            }
            effectiveUserId = currentUserId;
        }

        Page<Repair> page = new Page<>(pageNum, pageSize);
        if (admin && !Boolean.FALSE.equals(includeDeleted)) {
            return Result.success(repairMapper.selectPageIncludeDeleted(
                    page,
                    keyword,
                    type,
                    status,
                    effectiveUserId,
                    handlerId
            ));
        }
        LambdaQueryWrapper<Repair> queryWrapper = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isEmpty()) {
            queryWrapper.and(wrapper -> wrapper
                    .like(Repair::getTitle, keyword)
                    .or().like(Repair::getContent, keyword));
        }
        queryWrapper.and(w -> w.ne(Repair::getDeleted, 1).or().isNull(Repair::getDeleted));
        if (type != null) {
            queryWrapper.eq(Repair::getType, type);
        }
        if (status != null) {
            queryWrapper.eq(Repair::getStatus, status);
        }
        if (effectiveUserId != null) {
            queryWrapper.eq(Repair::getUserId, effectiveUserId);
        }
        if (handlerId != null) {
            queryWrapper.eq(Repair::getHandlerId, handlerId);
        }
        queryWrapper.orderByDesc(Repair::getUpdateTime, Repair::getCreateTime);
        Page<Repair> resultPage = repairService.page(page, queryWrapper);
        return Result.success(resultPage);
    }

    // 导出报修记录
    @Log("导出报修记录")
    @GetMapping("/export")
    public void exportRepair(HttpServletResponse response) throws IOException {
        if (!isAdmin()) {
            response.setStatus(403);
            return;
        }

        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("utf-8");
        String fileName = URLEncoder.encode("社区报修记录统计", StandardCharsets.UTF_8).replaceAll("\\+", "%20");
        response.setHeader("Content-disposition", "attachment;filename*=utf-8''" + fileName + ".xlsx");
        
        List<Repair> list = repairService.list();
        
        // 转换为VO以显示中文状态和格式化时间
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        List<RepairExcelVO> voList = list.stream().map(repair -> {
            RepairExcelVO vo = new RepairExcelVO();
            vo.setId(repair.getId());
            vo.setTitle(repair.getTitle());
            vo.setContent(repair.getContent());
            vo.setCost(repair.getCost());
            
            // 状态转换
            String statusText = "未知";
            if (repair.getStatus() != null) {
                switch (repair.getStatus()) {
                    case 0: statusText = "待处理"; break;
                    case 1: statusText = "处理中"; break;
                    case 2: statusText = "已完成"; break;
                    case 3: statusText = "已取消"; break;
                }
            }
            vo.setStatusText(statusText);
            
            // 类型转换
            String typeText = "常规报修";
            if (repair.getType() != null) {
                switch (repair.getType()) {
                    case 1: typeText = "水电维修"; break;
                    case 2: typeText = "家具维修"; break;
                    case 3: typeText = "电器维修"; break;
                    case 4: typeText = "其他维修"; break;
                }
            }
            vo.setTypeText(typeText);
            
            // 时间格式化
            if (repair.getCreateTime() != null) {
                vo.setCreateTimeText(repair.getCreateTime().format(formatter));
            }
            if (repair.getRepairTime() != null) {
                vo.setRepairTimeText(repair.getRepairTime().format(formatter));
            }
            
            return vo;
        }).collect(Collectors.toList());

        EasyExcel.write(response.getOutputStream(), RepairExcelVO.class).sheet("报修记录").doWrite(voList);
    }

    // 获取报修详情
    @GetMapping("/{id}")
    public Result<?> getRepairById(@PathVariable Long id) {
        Repair repair = repairService.getById(id);
        if (repair == null) {
            return Result.notFound();
        }
        
        System.out.println("查询报修详情 ID: " + id + ", userId: " + repair.getUserId() + ", handlerId: " + repair.getHandlerId());
        
        // 填充维修人员姓名
        if (repair.getHandlerId() != null) {
            User handler = userService.getById(repair.getHandlerId());
            if (handler != null) {
                String workerName = handler.getNickname() != null ? handler.getNickname() : handler.getUsername();
                repair.setWorker(workerName);
                System.out.println("填充维修人员: " + workerName);
            } else {
                System.out.println("未找到维修人员, ID: " + repair.getHandlerId());
            }
        }
        
        // 填充报修人姓名
        if (repair.getUserId() != null) {
            User reporter = userService.getById(repair.getUserId());
            if (reporter != null) {
                String reporterName = reporter.getNickname() != null ? reporter.getNickname() : reporter.getUsername();
                repair.setRepairPerson(reporterName);
                repair.setPhone(reporter.getPhone());
                System.out.println("填充报修人: " + reporterName);
            } else {
                System.out.println("未找到报修人, ID: " + repair.getUserId());
            }
        }
        
        if (!isAdmin() && !isRepairman()) {
            Long currentUserId = getCurrentUserId();
            if (currentUserId == null) {
                return Result.unauthorized();
            }
            if (repair.getUserId() == null || !repair.getUserId().equals(currentUserId)) {
                return Result.forbidden();
            }
            if (repair.getDeleted() != null && repair.getDeleted() == 1) {
                return Result.notFound();
            }
        }
        return Result.success(repair);
    }

    // 添加报修
    @Log("提交报修申请")
    @PostMapping
    public Result<?> addRepair(@RequestBody Repair repair) {
        Long currentUserId = getCurrentUserId();
        if (currentUserId == null) {
            return Result.unauthorized();
        }
        boolean admin = isAdmin();

        if (!admin) {
            repair.setUserId(currentUserId);
            repair.setCost(null);
        }
        repair.setStatus(0); // 待处理状态
        repair.setDeleted(0);
        repair.setCreateTime(java.time.LocalDateTime.now());
        repair.setUpdateTime(java.time.LocalDateTime.now());
        boolean success = repairService.save(repair);
        return success ? Result.success() : Result.error("提交报修失败");
    }

    // 更新报修
    @Log("修改报修信息")
    @PutMapping
    public Result<?> updateRepair(@RequestBody Repair repair) {
        if (repair == null || repair.getId() == null) {
            return Result.error("缺少必要参数");
        }

        Repair existing = repairService.getById(repair.getId());
        if (existing == null) {
            return Result.notFound();
        }

        if (!isAdmin()) {
            Long currentUserId = getCurrentUserId();
            if (currentUserId == null) {
                return Result.unauthorized();
            }
            if (existing.getUserId() == null || !existing.getUserId().equals(currentUserId)) {
                return Result.forbidden();
            }
            if (existing.getDeleted() != null && existing.getDeleted() == 1) {
                return Result.notFound();
            }

            repair.setUserId(existing.getUserId());
            repair.setStatus(existing.getStatus());
            repair.setHandlerId(existing.getHandlerId());
            repair.setNotes(existing.getNotes());
            repair.setCost(existing.getCost());
            if (repair.getImages() == null) {
                repair.setImages(existing.getImages());
            }
            repair.setDeleted(existing.getDeleted());
            repair.setCreateTime(existing.getCreateTime());

            if (repair.getTitle() == null) {
                repair.setTitle(existing.getTitle());
            }
            if (repair.getContent() == null) {
                repair.setContent(existing.getContent());
            }
            if (repair.getType() == null) {
                repair.setType(existing.getType());
            }
            if (repair.getRepairTime() == null) {
                repair.setRepairTime(existing.getRepairTime());
            }
        }

        repair.setUpdateTime(java.time.LocalDateTime.now());
        boolean success = repairService.updateById(repair);
        return success ? Result.success() : Result.error("更新报修信息失败");
    }

    // 删除报修
    @Log("删除报修记录")
    @DeleteMapping("/{id}")
    public Result<?> deleteRepair(@PathVariable Long id) {
        if (!isAdmin()) {
            return Result.forbidden();
        }
        boolean success = repairService.removeById(id);
        return success ? Result.success() : Result.error("删除报修失败");
    }

    @Log("用户删除报修记录")
    @DeleteMapping("/user-delete/{id}")
    public Result<?> userDeleteRepair(@PathVariable Long id) {
        Long currentUserId = getCurrentUserId();
        if (currentUserId == null) {
            return Result.unauthorized();
        }

        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        int updated = jdbcTemplate.update(
                "UPDATE `repair` SET `deleted` = 1, `deleted_by_staff` = 0, `update_time` = ? " +
                        "WHERE `id` = ? AND `user_id` = ? AND `status` IN (2,3) AND (IFNULL(`deleted`, 0) = 0)",
                now,
                id,
                currentUserId
        );
        if (updated > 0) {
            return Result.success();
        }

        Map<String, Object> row;
        try {
            row = jdbcTemplate.queryForMap("SELECT `user_id`,`status`,`deleted` FROM `repair` WHERE `id` = ?", id);
        } catch (Exception e) {
            return Result.notFound();
        }

        Long dbUserId = row.get("user_id") == null ? null : ((Number) row.get("user_id")).longValue();
        Integer status = row.get("status") == null ? null : ((Number) row.get("status")).intValue();
        Integer deleted = row.get("deleted") == null ? null : ((Number) row.get("deleted")).intValue();

        if (dbUserId == null || !dbUserId.equals(currentUserId)) {
            return Result.forbidden();
        }
        if (status == null || (status != 2 && status != 3)) {
            return Result.error("仅可删除已完成或已取消的报修单");
        }
        if (deleted != null && deleted == 1) {
            return Result.success();
        }
        return Result.error("删除报修失败");
    }

    @Log("管理员或维修人员删除报修记录")
    @RequestMapping(value = {"/staff-delete/{id}", "/staffDelete/{id}"}, method = {RequestMethod.DELETE, RequestMethod.POST})
    public Result<?> staffDeleteRepair(@PathVariable Long id) {
        Long currentUserId = getCurrentUserId();
        if (currentUserId == null) {
            return Result.unauthorized();
        }
        boolean admin = isAdmin();
        boolean repairman = isRepairman();
        if (!admin && !repairman) {
            return Result.forbidden();
        }

        Map<String, Object> row;
        try {
            row = jdbcTemplate.queryForMap(
                    "SELECT `handler_id`,`deleted` FROM `repair` WHERE `id` = ?",
                    id
            );
        } catch (Exception e) {
            return Result.notFound();
        }

        if (repairman) {
            Long dbHandlerId = row.get("handler_id") == null ? null : ((Number) row.get("handler_id")).longValue();
            if (dbHandlerId == null || !dbHandlerId.equals(currentUserId)) {
                return Result.forbidden();
            }
        }
        int removed = jdbcTemplate.update("DELETE FROM `repair` WHERE `id` = ?", id);
        if (removed > 0) {
            return Result.success();
        }
        Integer deleted = row.get("deleted") == null ? null : ((Number) row.get("deleted")).intValue();
        return (deleted != null && deleted == 1) ? Result.success() : Result.error("删除报修失败");
    }

    // 更新报修状态
    @Log("更新报修进度")
    @PutMapping("/status")
    public Result<?> updateRepairStatus(@RequestBody Map<String, Object> params) {
        if (params == null || !params.containsKey("id") || !params.containsKey("status")) {
            return Result.error("缺少必要参数");
        }

        Long id = Long.valueOf(params.get("id").toString());
        Integer status = Integer.valueOf(params.get("status").toString());
        String cancelReason = params.containsKey("cancelReason") && params.get("cancelReason") != null
                ? params.get("cancelReason").toString().trim()
                : null;

        Repair repair = repairService.getById(id);
        if (repair == null) {
            return Result.notFound();
        }

        if (status != null && status == 2) {
            return Result.error("维修人员完工需填写费用，请使用完工接口");
        }

        Long currentUserId = getCurrentUserId();
        boolean admin = isAdmin();
        if (currentUserId == null) {
            return Result.unauthorized();
        }

        if (status != null && status == 1) {
            if (repair.getHandlerId() == null) {
                return Result.error("请先指派维修人员");
            }
        }
        if (status != null && status == 3) {
            if (admin && (cancelReason == null || cancelReason.isBlank())) {
                return Result.error("请填写取消原因");
            }
        }

        if (!admin) {
            if (status != null && status == 3) {
                if (repair.getUserId() == null || !repair.getUserId().equals(currentUserId)) {
                    return Result.forbidden();
                }
            } else {
                return Result.forbidden();
            }
        }

        boolean success = repairService.updateRepairStatus(id, status, cancelReason, currentUserId);
        return success ? Result.success() : Result.error("更新状态失败");
    }

    @Log("维修完工并提交费用")
    @PostMapping("/complete")
    public Result<?> completeRepairPost(@RequestBody Map<String, Object> params) {
        return completeRepair(params);
    }

    @Log("维修完工并提交费用")
    @PutMapping("/complete")
    public Result<?> completeRepair(@RequestBody Map<String, Object> params) {
        if (!isRepairman()) {
            return Result.forbidden();
        }
        if (params == null || !params.containsKey("id") || !params.containsKey("cost")) {
            return Result.error("缺少必要参数");
        }
        Long currentUserId = getCurrentUserId();
        if (currentUserId == null) {
            return Result.unauthorized();
        }

        Long id = Long.valueOf(params.get("id").toString());
        BigDecimal cost;
        try {
            cost = new BigDecimal(params.get("cost").toString());
        } catch (Exception e) {
            return Result.error("费用格式不正确");
        }
        if (cost.compareTo(BigDecimal.ZERO) < 0) {
            return Result.error("费用不能为负数");
        }

        String completeImages = null;
        Object imagesObj = params.get("images");
        if (imagesObj != null) {
            if (imagesObj instanceof List<?> list) {
                completeImages = list.stream()
                        .filter(v -> v != null && !v.toString().isBlank())
                        .map(Object::toString)
                        .collect(Collectors.joining(","));
            } else {
                completeImages = imagesObj.toString();
            }
            if (completeImages != null && completeImages.isBlank()) {
                completeImages = null;
            }
        }

        Repair repair = repairService.getById(id);
        if (repair == null) {
            return Result.notFound();
        }
        if (repair.getHandlerId() == null || !repair.getHandlerId().equals(currentUserId)) {
            return Result.forbidden();
        }
        if (repair.getStatus() == null || repair.getStatus() != 1) {
            return Result.error("当前状态不允许完工");
        }

        boolean success = repairService.completeRepair(id, currentUserId, cost, completeImages);
        return success ? Result.success() : Result.error("完工提交失败");
    }

    @Log("用户支付报修费用")
    @PutMapping("/pay")
    public Result<?> payRepair(@RequestBody Map<String, Object> params) {
        if (params == null || !params.containsKey("id")) {
            return Result.error("缺少必要参数");
        }
        Long currentUserId = getCurrentUserId();
        if (currentUserId == null) {
            return Result.unauthorized();
        }
        Long id = Long.valueOf(params.get("id").toString());
        Repair repair = repairService.getById(id);
        if (repair == null) {
            return Result.notFound();
        }
        if (repair.getUserId() == null || !repair.getUserId().equals(currentUserId)) {
            return Result.forbidden();
        }
        if (repair.getStatus() == null || repair.getStatus() != 2) {
            return Result.error("当前状态不允许支付");
        }
        if (repair.getCost() == null) {
            return Result.error("费用未设置，无法支付");
        }
        try {
            boolean success = repairService.payRepair(id, currentUserId);
            return success ? Result.success() : Result.error("支付失败");
        } catch (IllegalStateException e) {
            String message = e.getMessage();
            if (message == null || message.isBlank()) {
                message = "支付失败";
            }
            return Result.error(message);
        }
    }
    
    // 指派维修人员
    @Log("指派维修人员")
    @PutMapping("/assign")
    public Result<?> assignRepair(@RequestBody Map<String, Object> params) {
        if (!isAdmin()) {
            return Result.forbidden();
        }
        Long id = Long.valueOf(params.get("id").toString());
        Long workerId = Long.valueOf(params.get("workerId").toString());
        Repair repair = repairService.getById(id);
        if (repair == null) {
            return Result.notFound();
        }
        if (repair.getDeleted() != null && repair.getDeleted() == 1) {
            return Result.error("报修单已删除，无法指派");
        }
        if (repair.getStatus() == null || repair.getStatus() != 0) {
            return Result.error("仅待处理报修单可指派，已取消工单不会再派单");
        }
        boolean success = repairService.assignRepair(id, workerId);
        return success ? Result.success() : Result.error("指派维修人员失败");
    }
    
    // 更新维修备注
    @Log("更新维修备注")
    @PutMapping("/notes")
    public Result<?> updateRepairNotes(@RequestBody Map<String, Object> params) {
        if (params == null || !params.containsKey("id")) {
            return Result.error("缺少必要参数");
        }
        Long id = Long.valueOf(params.get("id").toString());
        String notes = params.containsKey("notes") && params.get("notes") != null ? params.get("notes").toString() : null;
        Repair repair = repairService.getById(id);
        if (repair == null) {
            return Result.notFound();
        }
        Long currentUserId = getCurrentUserId();
        if (currentUserId == null) {
            return Result.unauthorized();
        }
        if (!isAdmin()) {
            if (!isRepairman()) {
                return Result.forbidden();
            }
            if (repair.getHandlerId() == null || !repair.getHandlerId().equals(currentUserId)) {
                return Result.forbidden();
            }
        }
        boolean success = repairService.updateHandlerNotes(id, notes);
        return success ? Result.success() : Result.error("更新备注失败");
    }

    @PostMapping({"/ai/suggest", "/common/phrases"})
    public Result<?> suggestForRepair(@RequestBody Map<String, Object> params) {
        if (!isAdmin() && !isRepairman()) {
            return Result.forbidden();
        }
        if (params == null || !params.containsKey("id")) {
            return Result.error("缺少必要参数");
        }

        Long id = Long.valueOf(params.get("id").toString());
        Repair repair = repairService.getById(id);
        if (repair == null) {
            return Result.notFound();
        }

        String title = repair.getTitle() == null ? "" : repair.getTitle();
        String content = repair.getContent() == null ? "" : repair.getContent();
        String text = (title + "\n" + content).trim();

        Integer suggestedType = inferRepairType(text);
        String suggestedTypeText = mapRepairTypeText(suggestedType);

        List<User> workers = userService.list(new LambdaQueryWrapper<User>()
                .eq(User::getRole, 2)
                .eq(User::getStatus, 1));

        User best = pickBestWorker(workers, suggestedType, text);
        String bestName = best == null ? null : (best.getNickname() != null && !best.getNickname().isBlank() ? best.getNickname() : best.getUsername());

        String suggestedNotes = buildRepairNotes(suggestedTypeText, bestName, text);
        if (containsAny(text, "漏水", "渗水")) {
            suggestedNotes = suggestedNotes + "\n关注渗漏点、阀门/接头松动与地漏/下水堵塞，拍照记录处理前后对比。";
        } else if (containsAny(text, "跳闸", "断电", "短路", "插座", "开关", "灯")) {
            suggestedNotes = suggestedNotes + "\n先排查配电箱回路与负载，确认无短路后再恢复供电，注意安全防护。";
        } else if (containsAny(text, "门", "锁", "窗")) {
            suggestedNotes = suggestedNotes + "\n检查合页、锁芯与门框变形情况，必要时更换配件并测试开合顺畅度。";
        } else if (containsAny(text, "空调", "冰箱", "洗衣机", "热水器", "电视")) {
            suggestedNotes = suggestedNotes + "\n先确认供电与插头接触，再排查设备故障现象，必要时建议专业检修。";
        }

        Map<String, Object> data = new HashMap<>();
        data.put("suggestedType", suggestedType);
        data.put("suggestedTypeText", suggestedTypeText);
        data.put("suggestedWorkerId", best == null ? null : best.getId());
        data.put("suggestedWorkerName", bestName);
        data.put("suggestedNotes", suggestedNotes);
        data.put("confidence", buildConfidence(suggestedType, best, text));
        return Result.success(data);
    }

    private String buildRepairNotes(String suggestedTypeText, String bestName, String text) {
        String worker = bestName == null || bestName.isBlank() ? "维修师傅" : bestName;
        List<String> times = List.of("1小时内", "2小时内", "今日内");
        List<String> templates = List.of(
                "建议按【%s】方向处理，优先安排%s于%s前往核查现场，必要时先断电/关闭阀门后再施工。",
                "建议优先按【%s】处置：由%s在%s到场确认故障点，做好安全隔离与记录，再安排维修处理。",
                "初步建议按【%s】处理：建议%s于%s到场，先确认影响范围与风险点，必要时先采取止损措施再进行修复。"
        );
        int idx = ThreadLocalRandom.current().nextInt(templates.size());
        int tIdx = ThreadLocalRandom.current().nextInt(times.size());
        String notes = String.format(templates.get(idx), suggestedTypeText, worker, times.get(tIdx));
        if (text == null || text.isBlank() || text.trim().length() < 6) {
            notes = notes + "\n为提升一次性处理成功率，建议补充：具体位置、故障现象、是否有异味/异响/渗漏、现场照片（如有）。";
        }
        return notes;
    }

    private double buildConfidence(Integer suggestedType, User bestWorker, String text) {
        double c = 0.45d;
        if (suggestedType != null) {
            c += 0.2d;
        }
        if (bestWorker != null) {
            c += 0.15d;
        }
        int len = text == null ? 0 : text.trim().length();
        if (len >= 50) {
            c += 0.1d;
        } else if (len >= 20) {
            c += 0.05d;
        } else if (len < 6) {
            c -= 0.15d;
        }
        return Math.min(0.95d, c);
    }

    private User pickBestWorker(List<User> workers, Integer suggestedType, String text) {
        if (workers == null || workers.isEmpty()) {
            return null;
        }

        String[] keywords = typeToSkillKeywords(suggestedType, text);
        int bestScore = Integer.MIN_VALUE;
        User best = null;
        for (User w : workers) {
            int score = 0;
            String skills = w.getSkills() == null ? "" : w.getSkills();
            for (String k : keywords) {
                if (k != null && !k.isBlank() && skills.contains(k)) {
                    score += 2;
                }
            }
            if (w.getNickname() != null && !w.getNickname().isBlank()) {
                score += 1;
            }
            if (score > bestScore) {
                bestScore = score;
                best = w;
            }
        }
        return best;
    }

    private String[] typeToSkillKeywords(Integer type, String text) {
        if (type == null) {
            return new String[] {"水电", "电工", "管道", "家具", "木工", "家电"};
        }
        return switch (type) {
            case 1 -> new String[] {"水电", "电工", "管道", "强电", "弱电"};
            case 2 -> new String[] {"家具", "木工", "门窗", "锁具"};
            case 3 -> new String[] {"家电", "空调", "制冷", "热水器"};
            default -> containsAny(text, "门", "锁", "窗") ? new String[] {"门窗", "锁具", "木工"} : new String[] {"综合", "维修"};
        };
    }

    private Integer inferRepairType(String text) {
        if (containsAny(text, "漏水", "渗水", "水管", "下水", "马桶", "水龙头", "水压", "停水")) {
            return 1;
        }
        if (containsAny(text, "跳闸", "断电", "短路", "电表", "插座", "开关", "照明", "灯", "线路")) {
            return 1;
        }
        if (containsAny(text, "门", "锁", "窗", "柜", "桌", "椅", "床", "家具")) {
            return 2;
        }
        if (containsAny(text, "空调", "冰箱", "洗衣机", "热水器", "电视", "家电", "电器")) {
            return 3;
        }
        return 4;
    }

    private String mapRepairTypeText(Integer type) {
        if (type == null) {
            return "其他维修";
        }
        return switch (type) {
            case 1 -> "水电维修";
            case 2 -> "家具维修";
            case 3 -> "电器维修";
            default -> "其他维修";
        };
    }

    private boolean containsAny(String text, String... keywords) {
        if (text == null || text.isEmpty() || keywords == null) {
            return false;
        }
        for (String k : keywords) {
            if (k != null && !k.isEmpty() && text.contains(k)) {
                return true;
            }
        }
        return false;
    }
}
