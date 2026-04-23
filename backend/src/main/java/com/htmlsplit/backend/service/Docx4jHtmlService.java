package com.htmlsplit.backend.service;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import org.docx4j.Docx4J;
import org.docx4j.convert.out.HTMLSettings;
import org.docx4j.openpackaging.exceptions.Docx4JException;
import org.docx4j.openpackaging.packages.WordprocessingMLPackage;
import org.springframework.stereotype.Service;

@Service
public class Docx4jHtmlService {

    public ConvertedHtml convert(Path filePath) {
        try {
            WordprocessingMLPackage wordprocessingMLPackage = WordprocessingMLPackage.load(filePath.toFile());

            try {
                return new ConvertedHtml(exportHtml(wordprocessingMLPackage, Docx4J.FLAG_EXPORT_PREFER_NONXSL));
            } catch (Exception primaryException) {
                try {
                    return new ConvertedHtml(exportHtml(wordprocessingMLPackage, Docx4J.FLAG_EXPORT_PREFER_XSL));
                } catch (Exception fallbackException) {
                    throw new IllegalArgumentException(
                        "docx4j 转换失败：" + summarize(primaryException) + "；回退导出仍失败：" + summarize(fallbackException)
                    );
                }
            }
        } catch (IllegalArgumentException exception) {
            throw exception;
        } catch (Docx4JException exception) {
            throw new IllegalArgumentException("docx4j 转换失败：" + summarize(exception));
        } catch (Exception exception) {
            throw new IllegalArgumentException("docx4j 转换失败");
        }
    }

    private String exportHtml(WordprocessingMLPackage wordprocessingMLPackage, int exportFlag) {
        try (ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            HTMLSettings htmlSettings = Docx4J.createHTMLSettings();
            htmlSettings.setOpcPackage(wordprocessingMLPackage);
            Docx4J.toHTML(htmlSettings, outputStream, exportFlag);

            String htmlContent = outputStream.toString(StandardCharsets.UTF_8);
            if (htmlContent.isBlank()) {
                throw new IllegalArgumentException("docx4j 未生成可展示的 HTML 内容");
            }

            return htmlContent;
        } catch (IllegalArgumentException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new IllegalStateException("docx4j HTML 输出失败", exception);
        }
    }

    private String summarize(Exception exception) {
        String message = exception.getMessage();
        if (message == null || message.isBlank()) {
            return exception.getClass().getSimpleName();
        }

        String normalized = message.replaceAll("\\s+", " ").trim();
        return normalized.length() > 180 ? normalized.substring(0, 180) + "..." : normalized;
    }

    public record ConvertedHtml(String htmlContent) {
    }
}
