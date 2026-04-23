package com.htmlsplit.backend.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.apache.poi.openxml4j.exceptions.InvalidFormatException;
import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.poi.openxml4j.opc.PackagePartName;
import org.apache.poi.openxml4j.opc.PackagingURIHelper;
import org.springframework.stereotype.Service;

@Service
public class OoxmlXmlService {

    private static final Set<String> SUPPORTED_EXTENSIONS = Set.of("docx", "xlsx");
    private final XmlSanitizationService xmlSanitizationService;

    public OoxmlXmlService(XmlSanitizationService xmlSanitizationService) {
        this.xmlSanitizationService = xmlSanitizationService;
    }

    public ExtractedXml extract(Path filePath, String extension) throws IOException {
        if (!SUPPORTED_EXTENSIONS.contains(extension)) {
            throw new IllegalArgumentException("当前 XML 展示仅支持 docx / xlsx 文件");
        }

        try (OPCPackage opcPackage = OPCPackage.open(filePath.toFile())) {
            PackagePart targetPart = findTargetPart(opcPackage, extension);
            String rawXml = readXml(targetPart);
            String sanitizedXml = xmlSanitizationService.sanitize(rawXml);
            return new ExtractedXml(targetPart.getPartName().getName(), sanitizedXml);
        } catch (InvalidFormatException exception) {
            throw new IllegalArgumentException("文件不是有效的 OOXML 文档");
        }
    }

    private PackagePart findTargetPart(OPCPackage opcPackage, String extension) throws InvalidFormatException {
        List<String> preferredPartNames = switch (extension) {
            case "docx" -> List.of("/word/document.xml");
            case "xlsx" -> List.of("/xl/worksheets/sheet1.xml", "/xl/workbook.xml");
            default -> List.of();
        };

        for (String preferredPartName : preferredPartNames) {
            PackagePartName packagePartName = PackagingURIHelper.createPartName(preferredPartName);
            if (opcPackage.containPart(packagePartName)) {
                return opcPackage.getPart(packagePartName);
            }
        }

        return opcPackage.getParts().stream()
            .filter(part -> part.getPartName().getName().endsWith(".xml"))
            .findFirst()
            .orElseThrow(() -> new IllegalArgumentException("未找到可展示的 XML 内容"));
    }

    private String readXml(PackagePart packagePart) throws IOException {
        try (InputStream inputStream = packagePart.getInputStream()) {
            return new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    public record ExtractedXml(String partName, String xmlContent) {
    }
}
