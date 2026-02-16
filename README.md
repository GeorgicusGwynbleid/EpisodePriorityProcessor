# Episode Priority Processor

A Java application that processes episode NDJSON files to assign priority values based on schedule overlaps and oldPriority timestamps.

## Overview

This application reads episode files from the `EpisodesJava` directory, identifies episodes with overlapping schedules, and assigns priority values based on their `oldPriority` field (conflict_edited timestamp). The processed files are written to the `EpisodeJavaFinal` directory.

## Priority Assignment Logic

For episodes with overlapping schedules:
1. Episodes are sorted by their `oldPriority` value (highest to lowest)
2. Priority values are assigned:
   - **Highest oldPriority** → Priority = 2 (or N-1 for N episodes)
   - **Second highest** → Priority = 1
   - **Lowest oldPriority** → Priority = 0
3. Episodes without overlaps get Priority = 0

### Example

If 3 episodes overlap:
- Episode A: oldPriority = 17321973129 → priority = 2
- Episode B: oldPriority = 4 → priority = 1  
- Episode C: oldPriority = -1231380 → priority = 0

## Configuration

Edit `config.properties`:

```properties
input.directory=/Users/george.pasatoiu/EpisodesJava
output.directory=/Users/george.pasatoiu/EpisodeJavaFinal

# Optional: number of parallel threads (default: CPU cores - 1)
#thread.count=7
```

## Building

```bash
mvn clean package
```

This creates:
- `target/episode-priority-processor-1.0.0.jar`
- `target/episode-priority-processor-1.0.0-jar-with-dependencies.jar` (runnable)

## Running

```bash
java -jar target/episode-priority-processor-1.0.0-jar-with-dependencies.jar
```

Or with custom config:

```bash
java -jar target/episode-priority-processor-1.0.0-jar-with-dependencies.jar /path/to/config.properties
```

## Directory Structure

### Input
```
EpisodesJava/
├── 2021/
│   ├── ucs1.ndjson
│   ├── ucs2.ndjson
│   └── ...
├── 2022/
│   └── ...
└── ...
```

### Output
```
EpisodeJavaFinal/
├── 2021/
│   ├── ucs1.jsonl (Elasticsearch Bulk API format)
│   ├── ucs2.jsonl
│   └── ...
├── 2022/
│   └── ...
└── ...
```

Each `.jsonl` file contains alternating action/document line pairs for the Elasticsearch Bulk API:
```json
{"index":{"_index":"episodes","_id":"576e12dc-a604-43af-9bac-1c71e5abd5ed"}}
{"episodeId":"576e12dc-a604-43af-9bac-1c71e5abd5ed","start":"2021-01-01T14:00:00Z",...,"priority":1}
```

## How It Works

1. **Collect files**: Scans all year subdirectories for `.ndjson` files
2. **Parallel dispatch**: Submits each file as an independent task to a thread pool
3. **Read episodes**: Loads all episodes from the file using Jackson with Afterburner
4. **Sweep-line overlap detection**: Sorts episodes by start time, then sweeps with a min-heap to find overlapping groups in O(n log n)
5. **Assign priorities**: Ranks overlapping episodes by oldPriority and assigns priority values
6. **Write output**: Writes Elasticsearch Bulk API JSONL (action + document line pairs) using buffered Jackson output

## Performance

Optimized for datasets with tens of millions of records across 15-20 years of data:

- **Sweep-line algorithm (O(n log n))**: Uses a PriorityQueue min-heap to track active episodes by end time, with Union-Find for transitive overlap grouping. Replaces the previous O(n²) pairwise comparison.
- **Parallel file processing**: Each station file is processed independently via a `FixedThreadPool`. Thread count defaults to CPU cores - 1, configurable via `thread.count` in `config.properties`.
- **Jackson with Afterburner**: Uses Jackson's bytecode-generation module for faster serialization/deserialization instead of Gson.
- **64KB buffered I/O**: Both reads and writes use 64KB buffers to minimize syscalls.
- **Low memory footprint**: Processes one station file at a time per thread; timestamps are parsed once and cached in arrays.

## Overlap Detection

Two episodes overlap if:
- Episode 1 starts before Episode 2 ends, AND
- Episode 2 starts before Episode 1 ends

Overlapping episodes are grouped transitively using Union-Find (if A overlaps B and B overlaps C, all three form one group).

Example overlaps:
- E1: 14:00-16:30, E2: 14:00-15:00 ✓
- E1: 14:00-16:30, E2: 14:45-17:00 ✓
- E1: 14:00-16:30, E2: 16:30-18:00 ✗ (no overlap)

## Logging

Logs are written to:
- Console (real-time)
- `logs/priority-processor.log` (persistent)
- Daily rotation with 30-day retention

## Requirements

- Java 17 or higher
- Maven 3.6+
- Input directory with NDJSON episode files

## Episode Model

Each episode must have:
- `episodeId`: Unique identifier
- `start`: ISO 8601 timestamp (e.g., "2021-01-01T14:00:00Z")
- `end`: ISO 8601 timestamp
- `oldPriority`: Long timestamp from conflict_edited field

Output adds:
- `priority`: Integer (0, 1, 2, etc.) based on overlap ranking
