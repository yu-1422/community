package com.comm.demo;

import com.comm.demo.mapper.CollectionMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import static org.junit.jupiter.api.Assertions.assertNotNull;

@ExtendWith(SpringExtension.class)
@SpringBootTest
public class SimpleMapperTest {

    @Autowired
    private CollectionMapper collectionMapper;

    @Test
    public void testCollectionMapperBean() {
        System.out.println("Testing CollectionMapper bean...");
        assertNotNull(collectionMapper, "CollectionMapper bean should be autowired successfully");
        System.out.println("CollectionMapper bean is successfully autowired!");
    }
}
