package com.episodeprocessor.priority;

import com.episodeprocessor.priority.service.ConfigService;
import com.episodeprocessor.priority.service.FileProcessor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Main {
    private static final Logger logger = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) {
        logger.info("========================================");
        logger.info("Episode Priority Processor Starting");
        logger.info("========================================");

        String configPath = args.length > 0 ? args[0] : "config.properties";

        try {
            ConfigService configService = new ConfigService(configPath);
            
            String inputDir = configService.getInputDirectory();
            String outputDir = configService.getOutputDirectory();
            
            int threadCount = configService.getThreadCount();
            
            logger.info("Input directory: {}", inputDir);
            logger.info("Output directory: {}", outputDir);
            logger.info("Thread count: {}", threadCount);

            FileProcessor fileProcessor = new FileProcessor(threadCount);
            fileProcessor.processAllFiles(inputDir, outputDir);

            logger.info("========================================");
            logger.info("Processing completed successfully!");
            logger.info("========================================");

        } catch (Exception e) {
            logger.error("Error during processing", e);
            System.exit(1);
        }
    }
}
