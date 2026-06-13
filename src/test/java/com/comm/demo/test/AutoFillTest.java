package com.comm.demo.test;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.comm.demo.DemoApplication;
import com.comm.demo.entity.Notice;
import com.comm.demo.mapper.NoticeMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.Rollback;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@ExtendWith(SpringExtension.class)
@SpringBootTest(classes = DemoApplication.class)
public class AutoFillTest {

    @Autowired
    private NoticeMapper noticeMapper;

    @Test
    @Transactional
    @Rollback
    public void testAutoFill() {
        // 创建一个新的公告
        Notice notice = new Notice();
        notice.setTitle("自动填充测试公告");
        notice.setContent("这是一个测试公告，用于验证MyBatis-Plus的自动填充功能");
        notice.setStatus(0);
        
        // 不设置createTime和updateTime，应该由自动填充处理
        
        // 插入公告
        System.out.println("开始插入公告...");
        int result = noticeMapper.insert(notice);
        System.out.println("插入结果: " + result);
        
        // 查询刚插入的公告
        Notice insertedNotice = noticeMapper.selectById(notice.getId());
        System.out.println("插入后的公告ID: " + insertedNotice.getId());
        System.out.println("创建时间: " + insertedNotice.getCreateTime());
        System.out.println("更新时间: " + insertedNotice.getUpdateTime());
        
        // 验证createTime和updateTime是否被自动填充
        assert insertedNotice.getCreateTime() != null : "创建时间未自动填充";
        assert insertedNotice.getUpdateTime() != null : "更新时间未自动填充";
        
        System.out.println("自动填充测试通过！");
    }
}
