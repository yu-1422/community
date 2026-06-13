package com.comm.demo.test;

import com.comm.demo.DemoApplication;
import com.comm.demo.entity.Notice;
import com.comm.demo.service.NoticeService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.Rollback;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@ExtendWith(SpringExtension.class)
@SpringBootTest(classes = DemoApplication.class)
public class AutoFillTest2 {

    @Autowired
    private NoticeService noticeService;

    @Test
    @Transactional
    @Rollback
    public void testAutoFill() {
        // 创建一个新的通知对象
        Notice notice = new Notice();
        notice.setTitle("自动填充测试公告2");
        notice.setContent("这是一个用于测试自动填充功能的公告");
        
        // 保存通知
        boolean saved = noticeService.save(notice);
        System.out.println("保存结果: " + saved);
        System.out.println("保存后的通知ID: " + notice.getId());
        
        // 验证自动填充的时间字段
        if (notice.getCreateTime() != null) {
            System.out.println("创建时间已自动填充: " + notice.getCreateTime());
        } else {
            System.out.println("创建时间未自动填充");
        }
        
        if (notice.getUpdateTime() != null) {
            System.out.println("更新时间已自动填充: " + notice.getUpdateTime());
        } else {
            System.out.println("更新时间未自动填充");
        }
        
        // 从数据库重新查询，验证数据
        Notice savedNotice = noticeService.getById(notice.getId());
        System.out.println("从数据库查询的创建时间: " + savedNotice.getCreateTime());
        System.out.println("从数据库查询的更新时间: " + savedNotice.getUpdateTime());
    }
}
