package com.comm.demo;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * 测试DemoApplication是否能成功启动并解决CollectionMapper注入问题
 */
public class DemoApplicationTest {

    @Test
    public void testDemoApplicationStartup() {
        // 启动DemoApplication
        System.out.println("Testing DemoApplication startup with CollectionMapper fix...");
        ConfigurableApplicationContext context = SpringApplication.run(DemoApplication.class, "--spring.main.web-application-type=none");
        
        // 验证应用上下文是否正确创建
        assertNotNull(context, "ApplicationContext should be created successfully");
        
        // 验证CollectionMapper是否能被正确注入
        try {
            Object collectionMapper = context.getBean("collectionMapper");
            assertNotNull(collectionMapper, "CollectionMapper should be successfully injected");
            System.out.println("CollectionMapper injection test passed!");
            
            // 验证CollectionService是否能被正确注入
            Object collectionService = context.getBean("collectionServiceImpl");
            assertNotNull(collectionService, "CollectionService should be successfully injected");
            System.out.println("CollectionService injection test passed!");
            
            // 验证CollectionController是否能被正确注入
            Object collectionController = context.getBean("collectionController");
            assertNotNull(collectionController, "CollectionController should be successfully injected");
            System.out.println("CollectionController injection test passed!");
        } catch (Exception e) {
            System.err.println("Error during bean lookup: " + e.getMessage());
            e.printStackTrace();
            throw e;
        } finally {
            // 关闭应用上下文
            context.close();
        }
    }
}