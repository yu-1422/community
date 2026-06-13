package com.comm.demo.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.comm.demo.entity.Comment;
import com.comm.demo.mapper.CommentMapper;
import com.comm.demo.service.CommentService;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class CommentServiceImpl extends ServiceImpl<CommentMapper, Comment> implements CommentService {

    @Override
    public List<Comment> getCommentsByPostId(Long postId) {
        return lambdaQuery().eq(Comment::getPostId, postId).orderByDesc(Comment::getCreateTime).list();
    }

    @Override
    public boolean incrementLikeCount(Long id) {
        return lambdaUpdate().eq(Comment::getId, id).setSql("like_count = like_count + 1").update();
    }

    @Override
    public boolean decrementLikeCount(Long id) {
        return lambdaUpdate().eq(Comment::getId, id).setSql("like_count = like_count - 1").update();
    }
}