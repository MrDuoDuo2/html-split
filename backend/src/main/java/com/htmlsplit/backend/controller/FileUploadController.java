package com.htmlsplit.backend.controller;

import com.htmlsplit.backend.service.FileStorageService;
import com.htmlsplit.backend.service.FileStorageService.StoredFile;
import com.htmlsplit.backend.service.OoxmlXmlService;
import com.htmlsplit.backend.service.OoxmlXmlService.ExtractedXml;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/files")
public class FileUploadController {

    private final FileStorageService fileStorageService;
    private final OoxmlXmlService ooxmlXmlService;

    public FileUploadController(FileStorageService fileStorageService, OoxmlXmlService ooxmlXmlService) {
        this.fileStorageService = fileStorageService;
        this.ooxmlXmlService = ooxmlXmlService;
    }

    @PostMapping("/upload")
    public ResponseEntity<Map<String, Object>> upload(@RequestParam("file") MultipartFile file) {
        try {
            StoredFile storedFile = fileStorageService.store(file);
            ExtractedXml extractedXml = ooxmlXmlService.extract(Path.of(storedFile.filePath()), storedFile.extension());
            return ResponseEntity.ok(
                Map.of(
                    "message", "上传并转换成功",
                    "originalFileName", storedFile.originalFileName(),
                    "storedFileName", storedFile.storedFileName(),
                    "filePath", storedFile.filePath(),
                    "size", storedFile.size(),
                    "xmlPartName", extractedXml.partName(),
                    "xmlContent", extractedXml.xmlContent()
                )
            );
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(Map.of("message", exception.getMessage()));
        } catch (IOException exception) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("message", "文件保存失败"));
        }
    }
}
