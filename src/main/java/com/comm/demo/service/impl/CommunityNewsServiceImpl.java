package com.comm.demo.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.comm.demo.entity.CommunityNews;
import com.comm.demo.mapper.CommunityNewsMapper;
import com.comm.demo.service.CommunityNewsService;
import org.springframework.stereotype.Service;

@Service
public class CommunityNewsServiceImpl extends ServiceImpl<CommunityNewsMapper, CommunityNews> implements CommunityNewsService {
}