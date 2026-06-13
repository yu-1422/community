package com.comm.demo.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.comm.demo.entity.Comment;
import java.util.List;

public interface CommentService extends IService<Comment> {
    // 自定义业务方法
    List<Comment> getCommentsByPostId(Long postId);
    boolean incrementLikeCount(Long id);
    boolean decrementLikeCount(Long id);
}