package com.comm.demo.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.comm.demo.entity.ComplainSuggestion;

public interface ComplainSuggestionService extends IService<ComplainSuggestion> {
    // 自定义业务方法
    boolean replyComplainSuggestion(Long id, String replyContent, Long replyUserId);
    boolean updateStatus(Long id, Integer status, Long replyUserId);
}