package com.comm.demo;

import com.comm.demo.mapper.CollectionMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(classes = DemoApplication.class)
public class CollectionMapperTest {

    @Autowired
    private CollectionMapper collectionMapper;

    @Test
    public void testMapperInjection() {
        // This test will fail if Spring can't inject CollectionMapper
        System.out.println("CollectionMapper injected: " + collectionMapper);
    }
}
