package com.dailystudy.api.common.storage;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 업로드 파일 저장소. 파일럿은 로컬 디스크(운영은 Docker 볼륨)에 저장하고 /api/public/files 로 내려준다.
 * 저장 경로는 yyyy/MM/{uuid}.{ext} 이며 원래 파일명은 쓰지 않는다.
 */
@Component
public class FileStorage {

    public record StoredFile(String path, String url) {
    }

    private final Path root;
    private final String publicBaseUrl;

    public FileStorage(@Value("${app.storage.local-dir}") String localDir,
            @Value("${app.storage.public-base-url}") String publicBaseUrl) {
        this.root = Path.of(localDir).toAbsolutePath().normalize();
        this.publicBaseUrl = publicBaseUrl.endsWith("/") ? publicBaseUrl.substring(0, publicBaseUrl.length() - 1) : publicBaseUrl;
    }

    public StoredFile store(InputStream content, String extension) throws IOException {
        LocalDate today = LocalDate.now();
        String relative = "%d/%02d/%s.%s".formatted(today.getYear(), today.getMonthValue(), UUID.randomUUID(), extension);
        Path target = root.resolve(relative).normalize();
        Files.createDirectories(target.getParent());
        Files.copy(content, target);
        return new StoredFile(relative, url(relative));
    }

    public String url(String relativePath) {
        return publicBaseUrl + "/" + relativePath;
    }

    /** 저장소 밖 경로(../ 등)는 거부한다. */
    public Optional<Path> resolve(String relativePath) {
        Path target = root.resolve(relativePath).normalize();
        if (!target.startsWith(root) || !Files.isRegularFile(target)) {
            return Optional.empty();
        }
        return Optional.of(target);
    }
}
