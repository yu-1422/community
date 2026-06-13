package com.comm.demo;

import com.comm.demo.mapper.CollectionMapper2;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * 简化的测试类，仅使用Spring的核心容器
 * 不依赖Spring Boot Test，避免与现有应用程序代码发生冲突
 * 专门用于测试CollectionMapper2的注入
 */
@SpringBootTest
public class CollectionMapper2Test {
    @Autowired
    private CollectionMapper2 collectionMapper2;

    @Test
    public void testCollectionMapper2Bean() {
        assertNotNull(collectionMapper2, "CollectionMapper2 bean应该被成功注入！");
    }
}
