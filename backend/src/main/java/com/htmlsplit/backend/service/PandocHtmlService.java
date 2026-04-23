package com.htmlsplit.backend.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class PandocHtmlService {

    private final String pandocCommand;

    public PandocHtmlService(@Value("${app.pandoc-command:pandoc}") String pandocCommand) {
        this.pandocCommand = pandocCommand;
    }

    public ConvertedHtml convert(Path filePath) throws IOException {
        ProcessBuilder processBuilder = new ProcessBuilder(
            pandocCommand,
            filePath.toAbsolutePath().toString(),
            "--from=docx",
            "--to=html5",
            "--standalone"
        );
        processBuilder.redirectErrorStream(true);

        final Process process;
        try {
            process = processBuilder.start();
        } catch (IOException exception) {
            throw new IllegalArgumentException("未找到 pandoc 命令，请先在系统中安装 pandoc");
        }

        String output;
        try (InputStream inputStream = process.getInputStream()) {
            output = new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
        }

        try {
            int exitCode = process.waitFor();
            if (exitCode != 0) {
                throw new IllegalArgumentException("Pandoc 转换失败：" + summarize(output));
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Pandoc 转换被中断");
        }

        return new ConvertedHtml(output);
    }

    private String summarize(String output) {
        String normalized = output == null ? "" : output.trim().replaceAll("\\s+", " ");
        if (normalized.isBlank()) {
            return "未返回具体错误信息";
        }

        return normalized.length() > 180 ? normalized.substring(0, 180) + "..." : normalized;
    }

    public record ConvertedHtml(String htmlContent) {
    }
}
