package org.example.qkl01.controller;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 为实时检测页提供图片文件读取，路径与前端 /api/annotation/files/{filename} 对应。
 */
@RestController
@RequestMapping("/annotation")
@Slf4j
public class AnnotationFileController {

    @Value("${detection.image.dir:./detectPicture/2}")
    private String imageDir;

    @GetMapping("/files/{filename:.+}")
    public ResponseEntity<Resource> getFile(@PathVariable("filename") String filename) {
        try {
            Path dir = Paths.get(imageDir).toAbsolutePath().normalize();
            Path file = dir.resolve(filename).normalize();
            if (!file.startsWith(dir) || !Files.isRegularFile(file)) {
                return ResponseEntity.notFound().build();
            }

            MediaType mediaType = resolveMediaType(file.getFileName().toString());
            return ResponseEntity.ok()
                    .contentType(mediaType)
                    .body(new FileSystemResource(file));
        } catch (Exception e) {
            log.warn("读取检测图片失败: {}", e.getMessage());
            return ResponseEntity.notFound().build();
        }
    }

    private MediaType resolveMediaType(String name) {
        String lower = name.toLowerCase();
        if (lower.endsWith(".png")) {
            return MediaType.IMAGE_PNG;
        }
        if (lower.endsWith(".bmp")) {
            return MediaType.parseMediaType("image/bmp");
        }
        return MediaType.IMAGE_JPEG;
    }
}
