package com.comm.demo.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/test-upload")
@PreAuthorize("hasAuthority('ROLE_ADMIN')")
public class TestUploadController {

    // 从配置文件中读取上传路径
    @Value("${file.upload-dir:./uploads}")
    private String uploadPath;

    // 图片访问的基础URL
    @Value("${file.access-url:/api/upload/}")
    private String accessUrl;

    @PostMapping
    public ResponseEntity<Map<String, Object>> uploadFile(@RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("code", 400, "message", "上传文件不能为空"));
        }

        try {
            // 创建上传目录
            File uploadDir = new File(uploadPath);
            if (!uploadDir.exists()) {
                uploadDir.mkdirs();
            }

            // 生成唯一文件名
            String originalFilename = file.getOriginalFilename();
            String fileExtension = originalFilename.substring(originalFilename.lastIndexOf("."));
            String timestamp = new SimpleDateFormat("yyyyMMddHHmmss").format(new Date());
            String uuid = UUID.randomUUID().toString().replace("-", "");
            String newFilename = timestamp + "_" + uuid + fileExtension;

            // 保存文件
            Path path = Paths.get(uploadPath + File.separator + newFilename);
            Files.write(path, file.getBytes());

            // 构建文件访问URL
            String fileUrl = accessUrl + newFilename;

            // 返回结果
            Map<String, Object> result = new HashMap<>();
            result.put("code", 200);
            result.put("message", "上传成功");
            result.put("data", Map.of("url", fileUrl));

            return ResponseEntity.ok(result);
        } catch (IOException e) {
            e.printStackTrace();
            return ResponseEntity.status(500).body(Map.of("code", 500, "message", "上传失败：" + e.getMessage()));
        }
    }

    // 添加简单的测试端点
    @GetMapping("/test")
    public ResponseEntity<String> test() {
        return ResponseEntity.ok("测试端点正常工作");
    }
}
