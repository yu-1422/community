package com.comm.demo.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.comm.demo.entity.ComplainSuggestion;
import com.comm.demo.mapper.ComplainSuggestionMapper;
import com.comm.demo.service.ComplainSuggestionService;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;

@Service
public class ComplainSuggestionServiceImpl extends ServiceImpl<ComplainSuggestionMapper, ComplainSuggestion> implements ComplainSuggestionService {

    @Override
    public boolean replyComplainSuggestion(Long id, String replyContent, Long replyUserId) {
        ComplainSuggestion complainSuggestion = getById(id);
        if (complainSuggestion == null) {
            return false;
        }
        complainSuggestion.setReplyContent(replyContent);
        complainSuggestion.setReplyUserId(replyUserId);
        complainSuggestion.setReplyTime(LocalDateTime.now());
        complainSuggestion.setStatus(2); // 已回复状态
        return updateById(complainSuggestion);
    }

    @Override
    public boolean updateStatus(Long id, Integer status, Long replyUserId) {
        ComplainSuggestion complainSuggestion = getById(id);
        if (complainSuggestion == null) {
            return false;
        }
        complainSuggestion.setStatus(status);
        complainSuggestion.setReplyUserId(replyUserId);
        complainSuggestion.setReplyTime(LocalDateTime.now());
        return updateById(complainSuggestion);
    }
}