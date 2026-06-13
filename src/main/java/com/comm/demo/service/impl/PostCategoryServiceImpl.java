package com.comm.demo.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.comm.demo.entity.PostCategory;
import com.comm.demo.mapper.PostCategoryMapper;
import com.comm.demo.service.PostCategoryService;
import org.springframework.stereotype.Service;

@Service
public class PostCategoryServiceImpl extends ServiceImpl<PostCategoryMapper, PostCategory> implements PostCategoryService {
}
