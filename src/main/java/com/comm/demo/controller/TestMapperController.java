package com.comm.demo.controller;

import com.comm.demo.mapper.CollectionMapper2;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 专门用于测试CollectionMapper2是否能够被正确注入的控制器
 * 这个控制器不依赖任何service，只测试mapper的注入
 */
@RestController
@RequestMapping("/api")
@PreAuthorize("hasAuthority('ROLE_ADMIN')")
public class TestMapperController {

    // 自动注入CollectionMapper2
    @Autowired
    private CollectionMapper2 collectionMapper2;

    /**
     * 测试接口，返回CollectionMapper2的注入状态
     */
    @GetMapping("/test-mapper")
    public String testMapper() {
        if (collectionMapper2 != null) {
            return "CollectionMapper2注入成功！类型：" + collectionMapper2.getClass().getName();
        } else {
            return "CollectionMapper2注入失败！";
        }
    }
}
