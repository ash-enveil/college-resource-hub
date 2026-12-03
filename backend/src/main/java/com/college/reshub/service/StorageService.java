package com.college.reshub.service;

import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Path;

/**
 * 文件存储抽象：当前实现为本地磁盘，后续换 MinIO/OSS 只需新增实现类，业务层无需改动。
 */
public interface StorageService {

    StoredFile store(MultipartFile file, String prefix);

    Path resolve(String relativePath);

    void delete(String relativePath);

    record StoredFile(String originalName, String relativePath, long size) {
    }
}
