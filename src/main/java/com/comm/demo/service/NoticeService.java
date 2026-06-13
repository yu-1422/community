package com.comm.demo.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.comm.demo.entity.Notice;
import java.util.List;

public interface NoticeService extends IService<Notice> {
    // 自定义业务方法
    List<Notice> getPublishedNotices(Integer type);
    boolean publishNotice(Long id, Long publisherId);
    boolean updateNoticeStatus(Long id, Integer status);
}