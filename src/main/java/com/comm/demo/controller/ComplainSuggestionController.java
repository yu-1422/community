package com.comm.demo.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.comm.demo.entity.ComplainSuggestion;
import com.comm.demo.entity.Notification;
import com.comm.demo.entity.User;
import com.comm.demo.mapper.ComplainSuggestionMapper;
import com.comm.demo.service.ComplainSuggestionService;
import com.comm.demo.service.NotificationService;
import com.comm.demo.service.UserService;
import com.comm.demo.util.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

@RestController
@RequestMapping("/complain-suggestion")
public class ComplainSuggestionController {

    @Autowired
    private ComplainSuggestionService complainSuggestionService;
    
    @Autowired
    private ComplainSuggestionMapper complainSuggestionMapper;
    
    @Autowired
    private UserService userService;

    @Autowired
    private NotificationService notificationService;

    private void sendComplaintNotification(Long receiverId, Long senderId, String title, String content) {
        if (receiverId == null || senderId == null || receiverId.equals(senderId)) {
            return;
        }
        Notification notification = new Notification();
        notification.setUserId(receiverId);
        notification.setSenderId(senderId);
        notification.setTitle(title);
        notification.setContent(content);
        notification.setType(4);
        notification.setReadStatus(0);
        notification.setCreateTime(LocalDateTime.now());
        notification.setUpdateTime(LocalDateTime.now());
        notificationService.save(notification);
    }

    private String getStatusText(Integer status) {
        if (status == null) {
            return "未知";
        }
        return switch (status) {
            case 0 -> "待处理";
            case 1 -> "处理中";
            case 2 -> "已解决";
            case 3 -> "已驳回";
            case 4 -> "已重新提交";
            case 5 -> "已撤回";
            default -> "未知";
        };
    }

    // 获取投诉建议列表 - 所有用户都可以访问
    @GetMapping("/list")
    @PreAuthorize("hasAnyAuthority('ROLE_USER', 'ROLE_ADMIN')")
    public Result<?> getComplainSuggestionList(@RequestParam(defaultValue = "1") Integer pageNum,
                                                      @RequestParam(defaultValue = "10") Integer pageSize,
                                                      String title,
                                                      Integer status,
                                                      Long userId,
                                                      @RequestParam(defaultValue = "false") Boolean includeDeleted) {
        Page<ComplainSuggestion> page = new Page<>(pageNum, pageSize);
        IPage<ComplainSuggestion> resultPage;
        if (isAdmin()) {
            if (Boolean.TRUE.equals(includeDeleted)) {
                resultPage = complainSuggestionMapper.selectPageIncludeDeleted(page, title, status, userId);
            } else {
                LambdaQueryWrapper<ComplainSuggestion> queryWrapper = new LambdaQueryWrapper<>();
                if (title != null && !title.isEmpty()) {
                    queryWrapper.like(ComplainSuggestion::getTitle, title);
                }
                if (status != null) {
                    queryWrapper.eq(ComplainSuggestion::getStatus, status);
                }
                if (userId != null) {
                    queryWrapper.eq(ComplainSuggestion::getUserId, userId);
                }
                queryWrapper.orderByDesc(ComplainSuggestion::getCreateTime);
                resultPage = complainSuggestionService.page(page, queryWrapper);
            }
        } else {
            Long currentUserId = getCurrentUserId();
            if (currentUserId == null) {
                return Result.unauthorized();
            }
            LambdaQueryWrapper<ComplainSuggestion> queryWrapper = new LambdaQueryWrapper<>();
            if (title != null && !title.isEmpty()) {
                queryWrapper.like(ComplainSuggestion::getTitle, title);
            }
            if (status != null) {
                queryWrapper.eq(ComplainSuggestion::getStatus, status);
            }
            queryWrapper.eq(ComplainSuggestion::getUserId, currentUserId);
            queryWrapper.eq(ComplainSuggestion::getDeleted, 0);
            queryWrapper.orderByDesc(ComplainSuggestion::getCreateTime);
            resultPage = complainSuggestionService.page(page, queryWrapper);
        }
        
        // 填充处理人信息
        List<ComplainSuggestion> records = resultPage.getRecords();
        for (ComplainSuggestion cs : records) {
            if (cs.getReplyUserId() != null) {
                User user = userService.getById(cs.getReplyUserId());
                if (user != null) {
                    cs.setHandler(user.getUsername());
                }
            }
        }
        
        return Result.success(resultPage);
    }

    // 获取投诉建议详情 - 所有用户都可以访问
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('ROLE_USER', 'ROLE_ADMIN')")
    public Result<?> getComplainSuggestionById(@PathVariable Long id) {
        ComplainSuggestion complainSuggestion;
        if (isAdmin()) {
            complainSuggestion = complainSuggestionMapper.selectByIdIncludeDeleted(id);
        } else {
            complainSuggestion = complainSuggestionService.getById(id);
        }
        if (complainSuggestion == null) {
            return Result.notFound();
        }
        if (!isAdmin()) {
            Long currentUserId = getCurrentUserId();
            if (currentUserId == null) {
                return Result.unauthorized();
            }
            if (complainSuggestion.getUserId() == null || !complainSuggestion.getUserId().equals(currentUserId)) {
                return Result.forbidden();
            }
            if (complainSuggestion.getDeleted() != null && complainSuggestion.getDeleted() == 1) {
                return Result.notFound();
            }
        }
        
        // 填充处理人信息
        if (complainSuggestion.getReplyUserId() != null) {
            User user = userService.getById(complainSuggestion.getReplyUserId());
            if (user != null) {
                complainSuggestion.setHandler(user.getUsername());
            }
        }
        
        return Result.success(complainSuggestion);
    }

    // 添加投诉建议 - 所有用户都可以访问
    @PostMapping
    @PreAuthorize("hasAnyAuthority('ROLE_USER', 'ROLE_ADMIN')")
    public Result<?> addComplainSuggestion(@RequestBody ComplainSuggestion complainSuggestion) {
        if (!isAdmin()) {
            Long currentUserId = getCurrentUserId();
            if (currentUserId == null) {
                return Result.unauthorized();
            }
            complainSuggestion.setUserId(currentUserId);
        }
        complainSuggestion.setStatus(0); // 待处理状态
        boolean success = complainSuggestionService.save(complainSuggestion);
        return success ? Result.success() : Result.error("添加投诉建议失败");
    }

    // 更新投诉建议 - 只有管理员可以访问
    @PutMapping
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public Result<?> updateComplainSuggestion(@RequestBody ComplainSuggestion complainSuggestion) {
        boolean success = complainSuggestionService.updateById(complainSuggestion);
        return success ? Result.success() : Result.error("更新投诉建议失败");
    }

    // 重新提交投诉建议 - 用户可对自己的已驳回/已撤回记录重新提交
    @PutMapping("/resubmit")
    @PreAuthorize("hasAnyAuthority('ROLE_USER', 'ROLE_ADMIN')")
    public Result<?> resubmitComplainSuggestion(@RequestBody Map<String, Object> payload) {
        if (payload == null || !payload.containsKey("id")) {
            return Result.error("缺少必要参数");
        }

        Long id = Long.valueOf(payload.get("id").toString());
        ComplainSuggestion complainSuggestion = complainSuggestionService.getById(id);
        if (complainSuggestion == null || (complainSuggestion.getDeleted() != null && complainSuggestion.getDeleted() == 1)) {
            return Result.notFound();
        }

        Long currentUserId = getCurrentUserId();
        if (currentUserId == null) {
            return Result.unauthorized();
        }

        if (!isAdmin()) {
            if (complainSuggestion.getUserId() == null || !complainSuggestion.getUserId().equals(currentUserId)) {
                return Result.error("无权重新提交该记录");
            }
            Integer currentStatus = complainSuggestion.getStatus();
            if (currentStatus == null || (currentStatus != 3 && currentStatus != 5)) {
                return Result.error("仅已驳回或已撤回的记录可以重新提交");
            }
        }

        String title = payload.get("title") == null ? "" : payload.get("title").toString().trim();
        String content = payload.get("content") == null ? "" : payload.get("content").toString().trim();
        String contactName = payload.get("contactName") == null ? "" : payload.get("contactName").toString().trim();
        String contactPhone = payload.get("contactPhone") == null ? "" : payload.get("contactPhone").toString().trim();
        String images = payload.get("images") == null ? null : payload.get("images").toString();

        if (title.isEmpty() || content.isEmpty() || contactName.isEmpty() || contactPhone.isEmpty()) {
            return Result.error("请填写完整信息后再重新提交");
        }

        complainSuggestion.setTitle(title);
        complainSuggestion.setContent(content);
        complainSuggestion.setContactName(contactName);
        complainSuggestion.setContactPhone(contactPhone);
        complainSuggestion.setImages(images);
        complainSuggestion.setStatus(0);
        complainSuggestion.setReplyContent(null);
        complainSuggestion.setReplyUserId(null);
        complainSuggestion.setReplyTime(null);
        complainSuggestion.setUpdateTime(LocalDateTime.now());

        boolean success = complainSuggestionService.updateById(complainSuggestion);
        return success ? Result.success() : Result.error("重新提交失败");
    }

    // 删除投诉建议（逻辑删除） - 只有管理员可以访问
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public Result<?> deleteComplainSuggestion(@PathVariable Long id) {
        ComplainSuggestion complainSuggestion = complainSuggestionMapper.selectByIdIncludeDeleted(id);
        if (complainSuggestion == null) {
            return Result.notFound();
        }
        if (complainSuggestion.getDeleted() != null && complainSuggestion.getDeleted() == 1) {
            return Result.success();
        }
        boolean success = complainSuggestionService.removeById(id);
        return success ? Result.success() : Result.error("删除投诉建议失败");
    }

    @DeleteMapping("/user-delete/{id}")
    @PreAuthorize("hasAnyAuthority('ROLE_USER', 'ROLE_ADMIN')")
    public Result<?> userDeleteComplainSuggestion(@PathVariable Long id) {
        Long currentUserId = getCurrentUserId();
        if (currentUserId == null) {
            return Result.unauthorized();
        }

        ComplainSuggestion complainSuggestion = complainSuggestionService.getById(id);
        if (complainSuggestion == null || complainSuggestion.getDeleted() == 1) {
            return Result.notFound();
        }

        if (complainSuggestion.getUserId() == null || !complainSuggestion.getUserId().equals(currentUserId)) {
            return Result.error("无权删除该记录");
        }

        if (complainSuggestion.getStatus() == null || complainSuggestion.getStatus() != 2) {
            return Result.error("仅已解决的记录可以删除");
        }

        boolean success = complainSuggestionService.removeById(id);
        return success ? Result.success() : Result.error("删除投诉建议失败");
    }

    @DeleteMapping("/hard-delete/{id}")
    @PreAuthorize("hasAnyAuthority('ROLE_USER', 'ROLE_ADMIN')")
    public Result<?> hardDeleteComplainSuggestion(@PathVariable Long id) {
        Long currentUserId = getCurrentUserId();
        if (currentUserId == null) {
            return Result.unauthorized();
        }

        ComplainSuggestion complainSuggestion = complainSuggestionService.getById(id);
        if (complainSuggestion == null || complainSuggestion.getDeleted() == 1) {
            return Result.notFound();
        }

        if (complainSuggestion.getUserId() == null || !complainSuggestion.getUserId().equals(currentUserId)) {
            return Result.error("无权删除该记录");
        }

        if (complainSuggestion.getStatus() == null || complainSuggestion.getStatus() != 5) {
            return Result.error("仅已撤回的记录可以彻底删除");
        }

        int rows = complainSuggestionMapper.hardDeleteById(id);
        return rows > 0 ? Result.success() : Result.error("删除投诉建议失败");
    }

    // 撤回投诉建议 - 用户仅可撤回自己且待处理的记录
    @RequestMapping(value = "/withdraw", method = {RequestMethod.PUT, RequestMethod.POST})
    @PreAuthorize("hasAnyAuthority('ROLE_USER', 'ROLE_ADMIN')")
    public Result<?> withdrawComplainSuggestion(@RequestBody Map<String, Object> params) {
        try {
            if (!params.containsKey("id")) {
                return Result.error("缺少必要参数");
            }

            Long id = Long.valueOf(params.get("id").toString());
            Long currentUserId = getCurrentUserId();
            if (currentUserId == null) {
                return Result.unauthorized();
            }

            ComplainSuggestion complainSuggestion = complainSuggestionService.getById(id);
            if (complainSuggestion == null || complainSuggestion.getDeleted() == 1) {
                return Result.notFound();
            }

            if (complainSuggestion.getUserId() == null || !complainSuggestion.getUserId().equals(currentUserId)) {
                return Result.error("无权撤回该记录");
            }

            if (complainSuggestion.getStatus() == null || complainSuggestion.getStatus() != 0) {
                return Result.error("仅待处理的记录可以撤回");
            }

            complainSuggestion.setStatus(5);
            complainSuggestion.setUpdateTime(LocalDateTime.now());
            boolean success = complainSuggestionService.updateById(complainSuggestion);
            return success ? Result.success() : Result.error("撤回失败");
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error("处理失败：" + e.getMessage());
        }
    }

    // 回复投诉建议 - 所有用户都可以访问
    @PutMapping("/reply")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public Result<?> replyComplainSuggestion(@RequestBody Map<String, Object> params) {
        Long id = Long.valueOf(params.get("id").toString());
        String replyContent = params.get("replyContent").toString();
        Long currentUserId = getCurrentUserId();
        if (currentUserId == null) {
            return Result.unauthorized();
        }
        boolean success = complainSuggestionService.replyComplainSuggestion(id, replyContent, currentUserId);
        if (success) {
            ComplainSuggestion complainSuggestion = complainSuggestionService.getById(id);
            if (complainSuggestion != null && complainSuggestion.getUserId() != null) {
                User sender = userService.getById(currentUserId);
                String senderName = sender != null && sender.getUsername() != null ? sender.getUsername() : "处理人";
                String csTitle = complainSuggestion.getTitle() != null ? complainSuggestion.getTitle() : "";
                sendComplaintNotification(
                        complainSuggestion.getUserId(),
                        currentUserId,
                        "投诉建议回复：" + csTitle,
                        senderName + " 回复了你的投诉建议：" + replyContent
                );
            }
        }
        return success ? Result.success() : Result.error("回复失败");
    }

    // 更新投诉建议状态 - 只有管理员可以访问
    @PutMapping("/status")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public Result<?> updateStatus(@RequestBody Map<String, Object> params) {
        try {
            // 确保所有必要参数都存在
            if (!params.containsKey("id") || !params.containsKey("status") || !params.containsKey("replyUserId")) {
                return Result.error("缺少必要参数");
            }
            
            Long id = Long.valueOf(params.get("id").toString());
            Integer status = Integer.valueOf(params.get("status").toString());
            Long replyUserId = Long.valueOf(params.get("replyUserId").toString());
            String handlingNotes = params.getOrDefault("handlingNotes", "").toString();
            
            // 先检查投诉是否存在
            ComplainSuggestion complainSuggestion = complainSuggestionService.getById(id);
            if (complainSuggestion == null || complainSuggestion.getDeleted() == 1) {
                return Result.notFound();
            }

            if (complainSuggestion.getStatus() != null && complainSuggestion.getStatus() == 5) {
                return Result.error("该记录已撤回，无法处理");
            }
            Integer oldStatus = complainSuggestion.getStatus();
            
            // 调用服务层方法更新状态
            boolean success = complainSuggestionService.updateStatus(id, status, replyUserId);
            
            // 如果更新成功且有处理说明，则更新回复内容
            if (success && !handlingNotes.isEmpty()) {
                complainSuggestion.setStatus(status);
                complainSuggestion.setReplyUserId(replyUserId);
                complainSuggestion.setReplyTime(LocalDateTime.now());
                complainSuggestion.setReplyContent(handlingNotes);
                complainSuggestionService.updateById(complainSuggestion);
            }

            if (success && complainSuggestion.getUserId() != null && (oldStatus == null || !oldStatus.equals(status))) {
                User sender = userService.getById(replyUserId);
                String senderName = sender != null && sender.getUsername() != null ? sender.getUsername() : "处理人";
                String statusText = getStatusText(status);
                String csTitle = complainSuggestion.getTitle() != null ? complainSuggestion.getTitle() : "";
                String content = senderName + " 更新了你的投诉建议《" + csTitle + "》状态为：" + statusText;
                if (!handlingNotes.isEmpty()) {
                    content = content + "\n处理说明：" + handlingNotes;
                }
                sendComplaintNotification(
                        complainSuggestion.getUserId(),
                        replyUserId,
                        "投诉建议状态更新：" + statusText,
                        content
                );
            }
            
            return success ? Result.success() : Result.error("更新状态失败");
        } catch (Exception e) {
            // 记录异常信息
            e.printStackTrace();
            return Result.error("处理失败：" + e.getMessage());
        }
    }

    @PostMapping({"/ai/suggest", "/common/phrases"})
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public Result<?> suggestForComplaint(@RequestBody Map<String, Object> params) {
        if (!isAdmin()) {
            return Result.forbidden();
        }
        if (params == null || !params.containsKey("id")) {
            return Result.error("缺少必要参数");
        }

        Long id = Long.valueOf(params.get("id").toString());
        ComplainSuggestion cs = complainSuggestionMapper.selectByIdIncludeDeleted(id);
        if (cs == null) {
            return Result.notFound();
        }

        String title = cs.getTitle() == null ? "" : cs.getTitle();
        String content = cs.getContent() == null ? "" : cs.getContent();
        String text = (title + "\n" + content).trim();

        List<String> tags = new ArrayList<>();
        int hit = 0;

        if (containsAny(text, "漏水", "渗水", "水管", "下水", "水压", "停水", "停电", "跳闸", "短路", "电表", "插座", "开关", "照明", "灯")) {
            tags.add("设施维护");
            hit++;
        }
        if (containsAny(text, "电梯", "楼道灯", "门禁", "道闸", "监控", "消防", "井盖")) {
            tags.add("公共设施");
            hit++;
        }
        if (containsAny(text, "噪音", "吵", "扰民", "装修", "深夜", "音响")) {
            tags.add("噪音扰民");
            hit++;
        }
        if (containsAny(text, "垃圾", "卫生", "异味", "清洁", "保洁", "虫", "老鼠", "蚊")) {
            tags.add("环境卫生");
            hit++;
        }
        if (containsAny(text, "停车", "车位", "占道", "乱停", "充电", "电动车")) {
            tags.add("停车管理");
            hit++;
        }
        if (containsAny(text, "安全", "陌生人", "盗窃", "打架", "门锁", "可疑")) {
            tags.add("安全隐患");
            hit++;
        }
        if (containsAny(text, "物业", "服务态度", "收费", "投诉", "催", "不处理")) {
            tags.add("物业服务");
            hit++;
        }
        if (containsAny(text, "建议", "希望", "优化", "改进", "反馈")) {
            tags.add("建议");
            hit++;
        }

        int suggestedStatus = 1;
        if (containsAny(text, "无需处理", "不用了", "已解决", "撤销")) {
            suggestedStatus = 2;
        }

        String tagText = tags.isEmpty() ? "问题" : String.join(" / ", tags);
        String contactPhone = cs.getContactPhone();
        if (contactPhone == null || contactPhone.isBlank()) {
            if (cs.getUserId() != null) {
                User submitter = userService.getById(cs.getUserId());
                if (submitter != null && submitter.getPhone() != null && !submitter.getPhone().isBlank()) {
                    contactPhone = submitter.getPhone();
                }
            }
        }
        contactPhone = normalizePhone(contactPhone);

        String suggestedHandlingNotes = buildComplaintHandlingNotes(tagText, text, contactPhone);
        if (containsAny(text, "漏水", "渗水")) {
            suggestedHandlingNotes = suggestedHandlingNotes + "\n如为室内漏水，请先关闭总阀，避免扩大损失。";
        }
        if (containsAny(text, "噪音", "扰民", "装修")) {
            suggestedHandlingNotes = suggestedHandlingNotes + "\n将核实噪音来源并督促整改，必要时联系相关住户沟通。";
        }
        if (containsAny(text, "安全", "盗窃", "打架", "可疑")) {
            suggestedHandlingNotes = suggestedHandlingNotes + "\n如情况紧急，建议优先联系警方或物业值班人员处理。";
        }

        double confidence = buildComplaintConfidence(text, hit);
        Map<String, Object> data = new HashMap<>();
        data.put("suggestedStatus", suggestedStatus);
        data.put("suggestedHandlingNotes", suggestedHandlingNotes);
        data.put("tags", tags);
        data.put("confidence", confidence);

        return Result.success(data);
    }

    private String buildComplaintHandlingNotes(String tagText, String text, String contactPhone) {
        List<String> times = List.of("1小时内", "2小时内", "今日内");
        List<String> templates = List.of(
                "已收到反馈（%s），已安排人员于%s核查处理。处理进展将通过系统消息通知，请保持电话%s畅通。",
                "您的%s反馈已受理，将在%s安排专员跟进。如有紧急情况，请联系物业或拨打电话%s。",
                "收到%s相关反馈，已指派人员在%s前往核查。处理结果会第一时间反馈，请留意通知（电话%s）。"
        );

        int tIdx = ThreadLocalRandom.current().nextInt(templates.size());
        int timeIdx = ThreadLocalRandom.current().nextInt(times.size());
        String notes = String.format(templates.get(tIdx), tagText, times.get(timeIdx), contactPhone);

        if (text == null || text.isBlank() || text.trim().length() < 6) {
            notes = notes + "\n为便于尽快处理，建议补充：具体位置、发生时间、现场照片/视频（如有）。";
        }
        return notes;
    }

    private double buildComplaintConfidence(String text, int hit) {
        int len = text == null ? 0 : text.trim().length();
        double c = len < 6 ? 0.2d : 0.35d;
        c += hit * 0.15d;
        if (len >= 50) {
            c += 0.1d;
        } else if (len >= 20) {
            c += 0.05d;
        }
        return Math.min(0.95d, c);
    }

    private String normalizePhone(String phone) {
        if (phone == null) {
            return "—";
        }
        String p = phone.trim();
        return p.isEmpty() ? "—" : p;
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

    private boolean isAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities() != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    private Long getCurrentUserId() {
        try {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication != null && authentication.isAuthenticated()
                    && !(authentication.getPrincipal() instanceof String
                    && "anonymousUser".equals(authentication.getPrincipal()))) {
                Object principal = authentication.getPrincipal();
                String username = null;

                if (principal instanceof String) {
                    username = (String) principal;
                } else if (principal instanceof org.springframework.security.core.userdetails.User) {
                    username = ((org.springframework.security.core.userdetails.User) principal).getUsername();
                }

                if (username != null) {
                    User user = userService.getByUsername(username);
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
}
