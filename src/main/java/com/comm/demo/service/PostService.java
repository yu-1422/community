package com.comm.demo.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.comm.demo.entity.Post;

public interface PostService extends IService<Post> {
    // 自定义业务方法
    boolean updatePostStatus(Long id, Integer status);
    boolean incrementViewCount(Long id);
    boolean incrementLikeCount(Long id);
    boolean decrementLikeCount(Long id);
    boolean incrementCommentCount(Long id);
    boolean decrementCommentCount(Long id);
}