package com.episodeprocessor.priority.service;

import com.episodeprocessor.priority.model.Episode;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.module.afterburner.AfterburnerModule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

public class FileProcessor {
    private static final Logger logger = LoggerFactory.getLogger(FileProcessor.class);
    private final ObjectMapper objectMapper;
    private final OverlapDetector overlapDetector;
    private final int threadCount;

    public FileProcessor() {
        this(Math.max(1, Runtime.getRuntime().availableProcessors() - 1));
    }

    public FileProcessor(int threadCount) {
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new AfterburnerModule());
        this.objectMapper.configure(SerializationFeature.INDENT_OUTPUT, false);
        this.objectMapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        this.objectMapper.configure(JsonGenerator.Feature.AUTO_CLOSE_TARGET, false);
        this.overlapDetector = new OverlapDetector();
        this.threadCount = threadCount;
        logger.info("FileProcessor initialized with {} threads", threadCount);
    }

    public void processAllFiles(String inputDir, String outputDir) throws IOException {
        Path inputPath = Paths.get(inputDir);
        Path outputPath = Paths.get(outputDir);

        if (!Files.exists(inputPath)) {
            throw new IOException("Input directory does not exist: " + inputDir);
        }

        Files.createDirectories(outputPath);
        logger.info("Processing files from: {}", inputDir);
        logger.info("Output will be written to: {}", outputDir);

        // Collect all file tasks: (inputFile, outputFile) pairs
        List<FileTask> tasks = new ArrayList<>();
        try (DirectoryStream<Path> yearDirs = Files.newDirectoryStream(inputPath)) {
            for (Path yearDir : yearDirs) {
                if (Files.isDirectory(yearDir)) {
                    String yearName = yearDir.getFileName().toString();
                    Path outputYearDir = outputPath.resolve(yearName);
                    Files.createDirectories(outputYearDir);

                    try (DirectoryStream<Path> ucsFiles = Files.newDirectoryStream(yearDir, "*.ndjson")) {
                        for (Path ucsFile : ucsFiles) {
                            String outputName = ucsFile.getFileName().toString()
                                    .replaceFirst("\\.ndjson$", ".jsonl");
                            Path outputFile = outputYearDir.resolve(outputName);
                            tasks.add(new FileTask(ucsFile, outputFile));
                        }
                    }
                }
            }
        }

        logger.info("Found {} NDJSON files to process across all year directories", tasks.size());

        // Process files in parallel
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        AtomicInteger completedCount = new AtomicInteger(0);
        AtomicLong totalEpisodes = new AtomicLong(0);
        int totalFiles = tasks.size();

        List<Future<Void>> futures = new ArrayList<>();
        for (FileTask task : tasks) {
            futures.add(executor.submit(() -> {
                try {
                    long count = processUcsFile(task.inputFile, task.outputFile);
                    totalEpisodes.addAndGet(count);
                    int done = completedCount.incrementAndGet();
                    if (done % 50 == 0 || done == totalFiles) {
                        logger.info("Progress: {}/{} files processed ({} episodes so far)",
                                done, totalFiles, totalEpisodes.get());
                    }
                } catch (Exception e) {
                    logger.error("Error processing file: {}", task.inputFile, e);
                }
                return null;
            }));
        }

        // Wait for all tasks to complete
        executor.shutdown();
        try {
            executor.awaitTermination(Long.MAX_VALUE, TimeUnit.DAYS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Processing interrupted", e);
        }

        // Check for exceptions
        for (Future<Void> future : futures) {
            try {
                future.get();
            } catch (ExecutionException e) {
                logger.error("Task failed", e.getCause());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        logger.info("All files processed successfully: {} files, {} total episodes",
                totalFiles, totalEpisodes.get());
    }

    private long processUcsFile(Path inputFile, Path outputFile) throws IOException {
        List<Episode> episodes = readEpisodes(inputFile);
        logger.debug("Read {} episodes from {}", episodes.size(), inputFile.getFileName());

        Map<String, List<Episode>> overlapGroups = overlapDetector.groupOverlappingEpisodes(episodes);
        logger.debug("Found {} overlap groups in {}", overlapGroups.size(), inputFile.getFileName());

        for (Map.Entry<String, List<Episode>> entry : overlapGroups.entrySet()) {
            List<Episode> group = entry.getValue();
            overlapDetector.assignPriorities(group);
        }

        for (Episode episode : episodes) {
            if (episode.getPriority() == null) {
                episode.setPriority(0);
            }
            if (episode.getConflictingEpisodes() == null) {
                episode.setConflictingEpisodes(new ArrayList<>());
            }
        }

        writeEpisodes(episodes, outputFile);
        return episodes.size();
    }

    private List<Episode> readEpisodes(Path file) throws IOException {
        List<Episode> episodes = new ArrayList<>();
        
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(Files.newInputStream(file)), 1 << 16)) { // 64KB buffer
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isEmpty()) {
                    continue;
                }
                
                try {
                    Episode episode = objectMapper.readValue(line, Episode.class);
                    episodes.add(episode);
                } catch (Exception e) {
                    logger.error("Error parsing episode from line in {}: {}", file.getFileName(), e.getMessage());
                }
            }
        }
        
        return episodes;
    }

    private void writeEpisodes(List<Episode> episodes, Path outputFile) throws IOException {
        try (BufferedWriter writer = new BufferedWriter(
                new OutputStreamWriter(Files.newOutputStream(outputFile,
                        StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING)), 1 << 16)) { // 64KB buffer
            for (Episode episode : episodes) {
                // Elasticsearch Bulk API action line
                writer.write("{\"index\":{\"_index\":\"episodes\",\"_id\":\"");
                writer.write(episode.getEpisodeId());
                writer.write("\"}}");
                writer.newLine();
                // Document line
                objectMapper.writeValue(writer, episode);
                writer.newLine();
            }
        }
    }

    private static class FileTask {
        final Path inputFile;
        final Path outputFile;

        FileTask(Path inputFile, Path outputFile) {
            this.inputFile = inputFile;
            this.outputFile = outputFile;
        }
    }
}
