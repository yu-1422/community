package com.comm.demo;

import com.comm.demo.mapper.CollectionMapper;
import com.comm.demo.mapper.PermissionMapper;
import com.comm.demo.mapper.RoleMapper;
import com.comm.demo.mapper.UserMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest(classes = DemoApplication.class)
public class MapperTest {

    @Autowired
    private CollectionMapper collectionMapper;
    
    @Autowired
    private PermissionMapper permissionMapper;
    
    @Autowired
    private RoleMapper roleMapper;
    
    @Autowired
    private UserMapper userMapper;
    
    @Test
    public void testMapperInjection() {
        System.out.println("Testing all mappers for proper injection...");
        assertNotNull(collectionMapper, "CollectionMapper should be properly injected");
        assertNotNull(permissionMapper, "PermissionMapper should be properly injected");
        assertNotNull(roleMapper, "RoleMapper should be properly injected");
        assertNotNull(userMapper, "UserMapper should be properly injected");
        System.out.println("All mappers are successfully injected!");
    }
}
