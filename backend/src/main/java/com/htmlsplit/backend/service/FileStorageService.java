package com.htmlsplit.backend.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

@Service
public class FileStorageService {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("docx");

    private final Path uploadDir;

    public FileStorageService(@Value("${app.upload-dir:uploads}") String uploadDir) {
        this.uploadDir = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    public StoredFile store(MultipartFile file) throws IOException {
        if (file.isEmpty()) {
            throw new IllegalArgumentException("上传文件不能为空");
        }

        String originalFileName = StringUtils.cleanPath(Objects.requireNonNullElse(file.getOriginalFilename(), ""));
        if (originalFileName.isBlank()) {
            throw new IllegalArgumentException("文件名不能为空");
        }

        String extension = extractExtension(originalFileName);
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new IllegalArgumentException("当前仅支持 docx 文件提取 OOXML XML");
        }

        Files.createDirectories(uploadDir);

        String storedFileName = UUID.randomUUID() + "." + extension;
        Path targetPath = uploadDir.resolve(storedFileName).normalize();
        file.transferTo(targetPath.toFile());

        return new StoredFile(originalFileName, storedFileName, targetPath.toString(), file.getSize(), extension);
    }

    private String extractExtension(String fileName) {
        int index = fileName.lastIndexOf('.');
        if (index < 0 || index == fileName.length() - 1) {
            return "";
        }

        return fileName.substring(index + 1).toLowerCase(Locale.ROOT);
    }

    public record StoredFile(String originalFileName, String storedFileName, String filePath, long size, String extension) {
    }
}
