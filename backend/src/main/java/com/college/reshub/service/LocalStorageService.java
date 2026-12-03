package com.college.reshub.service;

import com.college.reshub.common.BizException;
import com.college.reshub.config.AppProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.YearMonth;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * 本地磁盘存储实现：按资源类型 + 年月分目录，文件名使用 UUID，避免中文名与路径穿越问题。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LocalStorageService implements StorageService {

    private final AppProperties properties;

    @Override
    public StoredFile store(MultipartFile file, String prefix) {
        String originalName = StringUtils.cleanPath(
                file.getOriginalFilename() == null ? "file" : file.getOriginalFilename());
        String ext = extension(originalName);
        List<String> allowed = properties.getStorage().getAllowedExtensions();
        if (allowed == null || !allowed.contains(ext)) {
            throw new BizException("不支持的文件类型: " + (ext.isEmpty() ? "未知" : ext));
        }
        try {
            Path root = root();
            String month = YearMonth.now().toString();
            Path dir = root.resolve(prefix.toLowerCase(Locale.ROOT)).resolve(month);
            Files.createDirectories(dir);
            String storedName = UUID.randomUUID().toString().replace("-", "") + "." + ext;
            Path target = dir.resolve(storedName).normalize();
            if (!target.startsWith(root)) {
                throw new BizException("非法文件名");
            }
            file.transferTo(target);
            String relative = prefix.toLowerCase(Locale.ROOT) + "/" + month + "/" + storedName;
            return new StoredFile(originalName, relative, file.getSize());
        } catch (IOException e) {
            throw new BizException(500, "文件保存失败: " + e.getMessage());
        }
    }

    @Override
    public Path resolve(String relativePath) {
        Path root = root();
        Path file = root.resolve(relativePath).normalize();
        if (!file.startsWith(root) || !Files.exists(file)) {
            throw BizException.notFound("资源文件不存在");
        }
        return file;
    }

    @Override
    public void delete(String relativePath) {
        if (!StringUtils.hasText(relativePath)) {
            return;
        }
        try {
            Path root = root();
            Path file = root.resolve(relativePath).normalize();
            if (file.startsWith(root)) {
                Files.deleteIfExists(file);
            }
        } catch (IOException e) {
            log.warn("删除文件失败 path={} reason={}", relativePath, e.getMessage());
        }
    }

    private Path root() {
        return Paths.get(properties.getStorage().getRoot()).toAbsolutePath().normalize();
    }

    private String extension(String filename) {
        int dot = filename.lastIndexOf('.');
        return dot >= 0 ? filename.substring(dot + 1).toLowerCase(Locale.ROOT) : "";
    }
}
