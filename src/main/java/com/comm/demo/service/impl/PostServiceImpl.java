package com.comm.demo.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.comm.demo.entity.Post;
import com.comm.demo.mapper.PostMapper;
import com.comm.demo.service.PostService;
import org.springframework.stereotype.Service;

@Service
public class PostServiceImpl extends ServiceImpl<PostMapper, Post> implements PostService {

    @Override
    public boolean updatePostStatus(Long id, Integer status) {
        Post post = getById(id);
        if (post == null) {
            return false;
        }
        post.setStatus(status);
        return updateById(post);
    }

    @Override
    public boolean incrementViewCount(Long id) {
        return lambdaUpdate().eq(Post::getId, id).setSql("view_count = view_count + 1").update();
    }

    @Override
    public boolean incrementLikeCount(Long id) {
        return lambdaUpdate().eq(Post::getId, id).setSql("like_count = like_count + 1").update();
    }

    @Override
    public boolean decrementLikeCount(Long id) {
        return lambdaUpdate().eq(Post::getId, id).setSql("like_count = CASE WHEN like_count > 0 THEN like_count - 1 ELSE 0 END").update();
    }

    @Override
    public boolean incrementCommentCount(Long id) {
        return lambdaUpdate().eq(Post::getId, id).setSql("comment_count = comment_count + 1").update();
    }

    @Override
    public boolean decrementCommentCount(Long id) {
        return lambdaUpdate().eq(Post::getId, id).setSql("comment_count = comment_count - 1").update();
    }
}
