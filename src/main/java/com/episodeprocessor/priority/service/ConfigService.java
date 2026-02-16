package com.episodeprocessor.priority.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.FileInputStream;
import java.io.IOException;
import java.util.Properties;

public class ConfigService {
    private static final Logger logger = LoggerFactory.getLogger(ConfigService.class);
    private final Properties properties;

    public ConfigService(String configPath) throws IOException {
        properties = new Properties();
        try (FileInputStream fis = new FileInputStream(configPath)) {
            properties.load(fis);
            logger.info("Configuration loaded from: {}", configPath);
        }
    }

    public String getInputDirectory() {
        return properties.getProperty("input.directory");
    }

    public String getOutputDirectory() {
        return properties.getProperty("output.directory");
    }

    public int getThreadCount() {
        String value = properties.getProperty("thread.count");
        if (value != null && !value.isBlank()) {
            try {
                int count = Integer.parseInt(value.trim());
                if (count > 0) return count;
            } catch (NumberFormatException e) {
                logger.warn("Invalid thread.count '{}', using default", value);
            }
        }
        return Math.max(1, Runtime.getRuntime().availableProcessors() - 1);
    }
}
