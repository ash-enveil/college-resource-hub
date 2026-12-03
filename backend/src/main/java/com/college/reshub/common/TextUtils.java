package com.college.reshub.common;

import org.springframework.util.StringUtils;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * 文本处理工具：集中各 Service 里重复出现的“去空白 + 统一大小写”“标签归一化”逻辑。
 * 只做无副作用的纯函数处理，便于单元测试与复用。
 */
public final class TextUtils {

    /** 标签分隔符：中英文逗号、分号与顿号，允许连续出现 */
    private static final Pattern TAG_SEPARATOR = Pattern.compile("[,，;；、]+");

    private TextUtils() {
    }

    /**
     * 去首尾空白并转大写；null 原样返回，避免调用方反复判空。
     */
    public static String upper(String value) {
        return value == null ? null : value.trim().toUpperCase(Locale.ROOT);
    }

    /**
     * 标签归一化：统一使用英文逗号连接，过滤空标签；空输入返回空串（与入库默认值保持一致）。
     */
    public static String normalizeTags(String tags) {
        if (!StringUtils.hasText(tags)) {
            return "";
        }
        return String.join(",", TAG_SEPARATOR.split(tags));
    }

    /**
     * 取文件名主干（去掉最后一个扩展名）；空名回退为“未命名资源”。
     */
    public static String baseName(String filename, String fallback) {
        if (!StringUtils.hasText(filename)) {
            return fallback;
        }
        int dot = filename.lastIndexOf('.');
        return dot > 0 ? filename.substring(0, dot) : filename;
    }
}
