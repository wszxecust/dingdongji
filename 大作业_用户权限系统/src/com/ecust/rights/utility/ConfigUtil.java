package com.ecust.rights.utility;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Properties;

/**
 * 应用配置（作者信息与 DeepSeek 配置）UTF-8 读写工具类。
 */
public final class ConfigUtil {
    private static final String APP_CONFIG_PATH = "config/app.properties";

    private ConfigUtil() {
    }

    public static Properties loadAppConfig() {
        Properties props = new Properties();
        File file = new File(APP_CONFIG_PATH);
        if (!file.exists()) {
            return props;
        }
        InputStreamReader reader = null;
        try {
            reader = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8);
            props.load(reader);
        } catch (IOException e) {
            throw new RuntimeException("读取应用配置文件失败: " + e.getMessage(), e);
        } finally {
            if (reader != null) {
                try {
                    reader.close();
                } catch (IOException ignored) {
                }
            }
        }
        return props;
    }

    public static synchronized void saveAppConfig(Map<String, String> updates) {
        if (updates == null || updates.isEmpty()) {
            return;
        }
        Properties props = loadAppConfig();
        for (Map.Entry<String, String> entry : updates.entrySet()) {
            String key = entry.getKey();
            if (key == null || key.trim().isEmpty()) {
                continue;
            }
            String value = entry.getValue() == null ? "" : entry.getValue();
            props.setProperty(key.trim(), value);
        }

        File file = new File(APP_CONFIG_PATH);
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        OutputStreamWriter writer = null;
        try {
            writer = new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8);
            props.store(writer, "Application and DeepSeek Configuration (UTF-8)");
            writer.flush();
        } catch (IOException e) {
            throw new RuntimeException("保存应用配置文件失败: " + e.getMessage(), e);
        } finally {
            if (writer != null) {
                try {
                    writer.close();
                } catch (IOException ignored) {
                }
            }
        }
    }
}
