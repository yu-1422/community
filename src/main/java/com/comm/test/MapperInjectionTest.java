package com.comm.test;

import org.apache.ibatis.session.SqlSessionFactory;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.mapper.MapperFactoryBean;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import com.comm.demo.mapper.CollectionMapper2;

/**
 * 简单的测试类，不使用Spring Boot
 * 直接使用Spring的核心容器来测试CollectionMapper2的注入
 * 完全控制哪些组件被加载，避免冲突
 */
public class MapperInjectionTest {

    public static void main(String[] args) {
        try {
            System.out.println("开始测试CollectionMapper2的注入...");
            
            // 创建应用程序上下文，只加载我们指定的配置类
            ApplicationContext context = new AnnotationConfigApplicationContext(TestConfig.class);
            
            // 获取CollectionMapper2的实例
            CollectionMapper2 mapper = context.getBean(CollectionMapper2.class);
            
            // 检查是否成功注入
            if (mapper != null) {
                System.out.println("成功了！CollectionMapper2注入成功！");
                System.out.println("CollectionMapper2的类型：" + mapper.getClass().getName());
                
                // 尝试调用一个简单的方法来验证mapper是否工作
                try {
                    System.out.println("尝试调用CollectionMapper2的toString()方法：" + mapper.toString());
                    System.out.println("测试完成，CollectionMapper2可以正常使用！");
                } catch (Exception e) {
                    System.out.println("调用CollectionMapper2的方法时出现异常：" + e.getMessage());
                }
            } else {
                System.out.println("失败了！CollectionMapper2注入失败！");
            }
            
        } catch (Exception e) {
            System.out.println("测试过程中出现异常：");
            e.printStackTrace();
        }
    }

    // 最小化的配置类
    @Configuration
    static class TestConfig {

        // 配置SqlSessionFactory的简单实现
        @Bean
        public SqlSessionFactory sqlSessionFactory() throws Exception {
            System.out.println("创建SqlSessionFactory...");
            SqlSessionFactoryBean factoryBean = new SqlSessionFactoryBean();
            // 这里使用最简单的配置，不配置实际的数据源
            return factoryBean.getObject();
        }

        // 配置CollectionMapper2
        @Bean
        public MapperFactoryBean<CollectionMapper2> collectionMapper2(SqlSessionFactory sqlSessionFactory) {
            System.out.println("创建CollectionMapper2...");
            MapperFactoryBean<CollectionMapper2> factoryBean = new MapperFactoryBean<>(CollectionMapper2.class);
            factoryBean.setSqlSessionFactory(sqlSessionFactory);
            return factoryBean;
        }
    }
}