package com.comm.demo;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(classes = DemoApplication.class)
public class TestDatabase {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    public void testServiceData() {
        System.out.println("===== Testing service table data =====");
        
        // Check if table exists and count records
        try {
            Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM service", Integer.class);
            System.out.println("Total records in service table: " + count);
            
            // If there are records, print them
            if (count > 0) {
                System.out.println("\nRecords in service table:");
                jdbcTemplate.query("SELECT * FROM service", (rs, rowNum) -> {
                    System.out.println("ID: " + rs.getLong("id") + 
                                     ", Name: " + rs.getString("name") +
                                     ", Status: " + rs.getInt("status"));
                    return null;
                });
            }
        } catch (Exception e) {
            System.out.println("Error accessing database: " + e.getMessage());
            e.printStackTrace();
        }
        
        System.out.println("===== Test completed =====");
    }
}
