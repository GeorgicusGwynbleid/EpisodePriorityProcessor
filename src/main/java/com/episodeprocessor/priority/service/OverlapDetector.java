package com.episodeprocessor.priority.service;

import com.episodeprocessor.priority.model.Episode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

public class OverlapDetector {
    private static final Logger logger = LoggerFactory.getLogger(OverlapDetector.class);

    /**
     * Sweep-line algorithm for overlap grouping: O(n log n) instead of O(n^2).
     *
     * 1. Parse start/end times once and cache them.
     * 2. Sort episodes by start time.
     * 3. Use Union-Find to merge overlapping episodes into transitive groups.
     * 4. Maintain a PriorityQueue (min-heap by end time) of active episodes.
     *    For each new episode, evict expired ones, then union the new episode
     *    with every still-active episode.
     */
    public Map<String, List<Episode>> groupOverlappingEpisodes(List<Episode> episodes) {
        if (episodes.isEmpty()) {
            return Collections.emptyMap();
        }

        int n = episodes.size();

        // --- Step 1: parse timestamps once ---
        Instant[] starts = new Instant[n];
        Instant[] ends = new Instant[n];
        boolean[] valid = new boolean[n];

        for (int i = 0; i < n; i++) {
            try {
                starts[i] = Instant.parse(episodes.get(i).getStart());
                ends[i] = Instant.parse(episodes.get(i).getEnd());
                valid[i] = true;
            } catch (Exception e) {
                logger.warn("Error parsing dates for episode {}", episodes.get(i).getEpisodeId(), e);
                valid[i] = false;
            }
        }

        // --- Step 2: build index array sorted by start time ---
        Integer[] idx = new Integer[n];
        for (int i = 0; i < n; i++) idx[i] = i;
        Arrays.sort(idx, (a, b) -> {
            if (!valid[a] && !valid[b]) return 0;
            if (!valid[a]) return 1;
            if (!valid[b]) return -1;
            return starts[a].compareTo(starts[b]);
        });

        // --- Step 3: Union-Find ---
        int[] parent = new int[n];
        int[] rank = new int[n];
        for (int i = 0; i < n; i++) parent[i] = i;

        // --- Step 4: sweep-line with min-heap ordered by end time ---
        // Heap entries: [original index]
        PriorityQueue<Integer> activeHeap = new PriorityQueue<>(
                Comparator.comparing(i -> ends[i])
        );

        for (int sortedPos = 0; sortedPos < n; sortedPos++) {
            int cur = idx[sortedPos];
            if (!valid[cur]) continue;

            Instant curStart = starts[cur];

            // Evict episodes whose end <= curStart (no overlap)
            while (!activeHeap.isEmpty() && !ends[activeHeap.peek()].isAfter(curStart)) {
                activeHeap.poll();
            }

            // Everything still in the heap overlaps with cur → union them
            for (int active : activeHeap) {
                union(parent, rank, cur, active);
            }

            activeHeap.add(cur);
        }

        // --- Step 5: collect groups ---
        Map<Integer, List<Episode>> rootToGroup = new HashMap<>();
        for (int i = 0; i < n; i++) {
            int root = find(parent, i);
            rootToGroup.computeIfAbsent(root, k -> new ArrayList<>()).add(episodes.get(i));
        }

        Map<String, List<Episode>> overlapGroups = new HashMap<>();
        int groupId = 0;
        for (List<Episode> group : rootToGroup.values()) {
            if (group.size() > 1) {
                overlapGroups.put("overlap_group_" + groupId++, group);
                logger.debug("Found overlap group with {} episodes", group.size());
            }
        }

        return overlapGroups;
    }

    private int find(int[] parent, int x) {
        while (parent[x] != x) {
            parent[x] = parent[parent[x]]; // path compression
            x = parent[x];
        }
        return x;
    }

    private void union(int[] parent, int[] rank, int a, int b) {
        int ra = find(parent, a);
        int rb = find(parent, b);
        if (ra == rb) return;
        if (rank[ra] < rank[rb]) { int tmp = ra; ra = rb; rb = tmp; }
        parent[rb] = ra;
        if (rank[ra] == rank[rb]) rank[ra]++;
    }

    public boolean hasOverlap(Episode ep1, Episode ep2) {
        try {
            Instant start1 = Instant.parse(ep1.getStart());
            Instant end1 = Instant.parse(ep1.getEnd());
            Instant start2 = Instant.parse(ep2.getStart());
            Instant end2 = Instant.parse(ep2.getEnd());

            return start1.isBefore(end2) && start2.isBefore(end1);
        } catch (Exception e) {
            logger.warn("Error parsing dates for overlap detection: ep1={}, ep2={}", 
                    ep1.getEpisodeId(), ep2.getEpisodeId(), e);
            return false;
        }
    }

    public void assignPriorities(List<Episode> overlappingEpisodes) {
        List<Episode> sorted = overlappingEpisodes.stream()
                .sorted((e1, e2) -> {
                    Long p1 = e1.getOldPriority();
                    Long p2 = e2.getOldPriority();
                    
                    if (p1 == null && p2 == null) return 0;
                    if (p1 == null) return 1;
                    if (p2 == null) return -1;
                    
                    return Long.compare(p2, p1);
                })
                .collect(Collectors.toList());

        int size = sorted.size();
        for (int i = 0; i < size; i++) {
            Episode episode = sorted.get(i);
            
            if (size == 2) {
                episode.setPriority(i == 0 ? 1 : 0);
            } else {
                int priority = size - 1 - i;
                episode.setPriority(priority);
            }
            
            List<String> conflictingIds = new ArrayList<>();
            for (Episode other : overlappingEpisodes) {
                if (!other.getEpisodeId().equals(episode.getEpisodeId()) && 
                    other.getOldMongoId() != null) {
                    conflictingIds.add(other.getOldMongoId());
                }
            }
            episode.setConflictingEpisodes(conflictingIds);
            
            logger.debug("Episode {} assigned priority {} with {} conflicts (oldPriority={})", 
                    episode.getEpisodeId(), episode.getPriority(), conflictingIds.size(), episode.getOldPriority());
        }
    }
}
