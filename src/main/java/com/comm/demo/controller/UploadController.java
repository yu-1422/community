package com.comm.demo.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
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
import java.util.Set;

@RestController
@RequestMapping("/upload")
public class UploadController {

    // 从配置文件中读取上传路径
    @Value("${file.upload-dir:./uploads}")
    private String uploadPath;

    // 图片访问的基础URL
    @Value("${file.access-url:/api/upload/}")
    private String accessUrl;

    private static final long MAX_UPLOAD_BYTES = 5L * 1024 * 1024;
    private static final Set<String> ALLOWED_IMAGE_EXT = Set.of(".png", ".jpg", ".jpeg", ".gif", ".webp");

    @PostMapping
    public ResponseEntity<Map<String, Object>> uploadFile(@RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("code", 400, "message", "上传文件不能为空"));
        }
        if (file.getSize() > MAX_UPLOAD_BYTES) {
            return ResponseEntity.badRequest().body(Map.of("code", 400, "message", "文件过大（最大5MB）"));
        }

        try {
            // 创建上传目录
            File uploadDir = new File(uploadPath);
            if (!uploadDir.exists()) {
                uploadDir.mkdirs();
            }

            // 生成唯一文件名
            String originalFilename = file.getOriginalFilename();
            String fileExtension = "";
            if (originalFilename != null) {
                int dotIndex = originalFilename.lastIndexOf('.');
                if (dotIndex >= 0 && dotIndex < originalFilename.length() - 1) {
                    String ext = originalFilename.substring(dotIndex);
                    if (ext.length() <= 16) {
                        fileExtension = ext.toLowerCase();
                    }
                }
            }
            if (!ALLOWED_IMAGE_EXT.contains(fileExtension)) {
                return ResponseEntity.badRequest().body(Map.of("code", 400, "message", "仅支持上传图片（png/jpg/jpeg/gif/webp）"));
            }
            String contentType = file.getContentType();
            if (contentType == null || !contentType.toLowerCase().startsWith("image/")) {
                return ResponseEntity.badRequest().body(Map.of("code", 400, "message", "文件类型不合法"));
            }
            String timestamp = new SimpleDateFormat("yyyyMMddHHmmss").format(new Date());
            String uuid = UUID.randomUUID().toString().replace("-", "");
            String newFilename = timestamp + "_" + uuid + fileExtension;

            // 保存文件
            Path uploadDirPath = Paths.get(uploadPath).toAbsolutePath().normalize();
            Path path = uploadDirPath.resolve(newFilename).normalize();
            file.transferTo(path);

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

    @PutMapping
    public ResponseEntity<Map<String, Object>> uploadFileViaPut(@RequestParam("file") MultipartFile file) {
        return uploadFile(file);
    }

    // 添加图片访问端点
    @GetMapping("/{filename}")
    public ResponseEntity<byte[]> getImage(@PathVariable String filename) {
        try {
            if (filename == null
                    || filename.contains("..")
                    || filename.contains("/")
                    || filename.contains("\\")
                    || filename.isBlank()) {
                return ResponseEntity.notFound().build();
            }
            String lower = filename.toLowerCase();
            int dot = lower.lastIndexOf('.');
            if (dot <= 0) {
                return ResponseEntity.notFound().build();
            }
            String ext = lower.substring(dot);
            if (!ALLOWED_IMAGE_EXT.contains(ext)) {
                return ResponseEntity.notFound().build();
            }

            Path uploadDirPath = Paths.get(uploadPath).toAbsolutePath().normalize();
            Path filePath = uploadDirPath.resolve(filename).normalize();
            if (!filePath.startsWith(uploadDirPath) || !Files.exists(filePath) || !Files.isRegularFile(filePath)) {
                return ResponseEntity.notFound().build();
            }

            byte[] imageData = Files.readAllBytes(filePath);
            String contentType = Files.probeContentType(filePath);
            if (contentType == null || contentType.isBlank()) {
                contentType = "application/octet-stream";
            }
            if (!contentType.toLowerCase().startsWith("image/")) {
                return ResponseEntity.notFound().build();
            }
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_TYPE, contentType)
                    .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + filename + "\"")
                    .body(imageData);
        } catch (IOException e) {
            return ResponseEntity.notFound().build();
        }
    }
}
