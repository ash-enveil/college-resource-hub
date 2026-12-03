-- MySQL 8.0 初始化脚本（一次性执行；默认走 H2 时无需执行）
CREATE DATABASE IF NOT EXISTS resource_hub DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE resource_hub;

CREATE TABLE IF NOT EXISTS specialty (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    code VARCHAR(32),
    description VARCHAR(500),
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS course (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    specialty_id BIGINT,
    code VARCHAR(32),
    name VARCHAR(150) NOT NULL,
    description VARCHAR(500),
    credit DECIMAL(4, 1),
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    KEY idx_course_specialty (specialty_id)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS chapter (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    course_id BIGINT NOT NULL,
    sort_no INT DEFAULT 1,
    title VARCHAR(150) NOT NULL,
    description VARCHAR(500),
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    KEY idx_chapter_course (course_id)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS course_offering (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    course_id BIGINT NOT NULL,
    semester VARCHAR(32) NOT NULL,
    class_name VARCHAR(64),
    teacher_id BIGINT,
    status VARCHAR(16) DEFAULT 'OPEN',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    KEY idx_offering_course (course_id, semester)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS competition_category (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    level VARCHAR(32),
    course_direction_id BIGINT,
    description VARCHAR(500),
    created_by BIGINT,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS sys_user (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(64) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    real_name VARCHAR(64),
    role VARCHAR(16) NOT NULL,
    specialty_id BIGINT,
    status VARCHAR(16) DEFAULT 'ACTIVE',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS resource_item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    type VARCHAR(16) NOT NULL,
    category VARCHAR(32) NOT NULL,
    title VARCHAR(200) NOT NULL,
    description VARCHAR(1000),
    course_id BIGINT,
    chapter_id BIGINT,
    competition_category_id BIGINT,
    uploader_id BIGINT,
    version VARCHAR(32),
    tags VARCHAR(300),
    file_name VARCHAR(255),
    file_path VARCHAR(500),
    file_size BIGINT,
    external_url VARCHAR(500),
    audit_status VARCHAR(16) DEFAULT 'PENDING',
    audit_remark VARCHAR(500),
    shelf_status VARCHAR(8) DEFAULT 'OFF',
    view_count INT DEFAULT 0,
    download_count INT DEFAULT 0,
    favorite_count INT DEFAULT 0,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    KEY idx_resource_type_status (type, audit_status, shelf_status),
    KEY idx_resource_course (course_id),
    KEY idx_resource_chapter (chapter_id),
    KEY idx_resource_competition (competition_category_id),
    KEY idx_resource_created (created_at)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS resource_audit (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    resource_id BIGINT NOT NULL,
    auditor_id BIGINT NOT NULL,
    action VARCHAR(16) NOT NULL,
    remark VARCHAR(500),
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    KEY idx_audit_resource (resource_id)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS external_link (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(200) NOT NULL,
    url VARCHAR(500) NOT NULL,
    tags VARCHAR(300),
    description VARCHAR(500),
    submitter_id BIGINT,
    status VARCHAR(16) DEFAULT 'PENDING',
    audit_remark VARCHAR(500),
    favorite_count INT DEFAULT 0,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    KEY idx_link_status (status, created_at)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS user_behavior (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    resource_id BIGINT NOT NULL,
    behavior_type VARCHAR(16) NOT NULL,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    KEY idx_behavior_user (user_id),
    KEY idx_behavior_resource (resource_id),
    KEY idx_behavior_time (created_at)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS favorite (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    resource_id BIGINT NOT NULL,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_favorite_user_resource (user_id, resource_id)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS link_favorite (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    link_id BIGINT NOT NULL,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_link_favorite (user_id, link_id)
) ENGINE = InnoDB;
