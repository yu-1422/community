package com.comm.demo;

import com.comm.demo.service.CollectionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(classes = DemoApplication.class)
public class CollectionServiceTest {

    @Autowired
    private CollectionService collectionService;
    
    @Test
    public void testCollectionServiceInjection() {
        System.out.println("Testing CollectionService injection specifically...");
        assertNotNull(collectionService, "CollectionService should be properly injected");
        System.out.println("CollectionService injection successful!");
    }
}
