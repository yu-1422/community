package com.comm.demo.test;

import com.comm.demo.entity.Notice;
import com.comm.demo.mapper.NoticeMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.Rollback;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(classes = com.comm.demo.DemoApplication.class)
public class AutoFillRealTest {

    @Autowired
    private NoticeMapper noticeMapper;

    @Test
    @Transactional
    @Rollback
    public void testRealAutoFill() {
        // 创建测试通知对象
        Notice notice = new Notice();
        notice.setTitle("真实环境自动填充测试");
        notice.setContent("自动填充测试");
        notice.setStatus(1);
        
        // 保存通知
        int rowsInserted = noticeMapper.insert(notice);
        assertTrue(rowsInserted > 0, "记录保存失败");
        assertNotNull(notice.getId(), "ID未自动生成");
        
        // 验证自动填充的时间字段
        assertNotNull(notice.getCreateTime(), "创建时间未自动填充");
        assertNotNull(notice.getUpdateTime(), "更新时间未自动填充");
        
        // 检查时间是否合理（不超过当前时间1分钟）
        LocalDateTime now = LocalDateTime.now();
        assertTrue(notice.getCreateTime().isBefore(now.plus(1, ChronoUnit.MINUTES)), "创建时间异常");
        assertTrue(notice.getUpdateTime().isBefore(now.plus(1, ChronoUnit.MINUTES)), "更新时间异常");
        
        System.out.println("自动填充测试成功！记录ID: " + notice.getId() + ", 创建时间：" + notice.getCreateTime() + ", 更新时间：" + notice.getUpdateTime());
    }
}
