package com.comm.demo.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Debug controller to test Spring Boot path resolution
 */
@RestController
@RequestMapping("/api/debug")
@PreAuthorize("hasAuthority('ROLE_ADMIN')")
public class DebugController {

    @GetMapping("/test")
    public String test() {
        return "Debug controller is working!";
    }
    
    // Test path with same structure as complaint/list
    @GetMapping("/complaint/list")
    public String testComplaintPath() {
        return "Debug complaint path is accessible!";
    }
}
