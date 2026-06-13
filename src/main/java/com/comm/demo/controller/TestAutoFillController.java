package com.comm.demo.controller;

import com.comm.demo.entity.Notice;
import com.comm.demo.service.NoticeService;
import com.comm.demo.util.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.time.LocalDateTime;

/**
 * 专门用于测试自动填充功能的控制器
 */
@RestController
@RequestMapping("/test-auto-fill")
@PreAuthorize("hasAuthority('ROLE_ADMIN')")
public class TestAutoFillController {

    @Autowired
    private NoticeService noticeService;

    /**
     * 测试自动填充功能
     */
    @PostMapping
    public Result<?> testAutoFill() {
        // 创建一个新的通知对象
        Notice notice = new Notice();
        notice.setTitle("测试自动填充功能 - " + LocalDateTime.now());
        notice.setContent("这是一个专门用于测试自动填充功能的公告");
        notice.setStatus(0);
        
        // 记录保存前的状态
        System.out.println("保存前createTime: " + notice.getCreateTime());
        System.out.println("保存前updateTime: " + notice.getUpdateTime());
        
        // 保存通知
        boolean saved = noticeService.save(notice);
        
        // 记录保存后的状态
        System.out.println("保存后createTime: " + notice.getCreateTime());
        System.out.println("保存后updateTime: " + notice.getUpdateTime());
        
        // 从数据库重新查询，验证数据
        Notice savedNotice = noticeService.getById(notice.getId());
        System.out.println("数据库中createTime: " + savedNotice.getCreateTime());
        System.out.println("数据库中updateTime: " + savedNotice.getUpdateTime());
        
        // 返回结果
        if (saved && savedNotice.getCreateTime() != null && savedNotice.getUpdateTime() != null) {
            return Result.success("自动填充功能正常工作！" + 
                "\n创建时间: " + savedNotice.getCreateTime() + 
                "\n更新时间: " + savedNotice.getUpdateTime());
        } else {
            return Result.error("自动填充功能异常！" + 
                "\n创建时间: " + (savedNotice != null ? savedNotice.getCreateTime() : "null") + 
                "\n更新时间: " + (savedNotice != null ? savedNotice.getUpdateTime() : "null"));
        }
    }
}
