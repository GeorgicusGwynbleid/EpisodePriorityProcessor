package com.episodeprocessor.priority.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public class Episode {
    private String episodeId;
    private String notes;
    private String oldMongoId;
    private String dayOfTheWeek;
    private String start;
    private String end;
    private String airtimeId;
    private String oldMongoAirtimeId;
    private String programId;
    private String oldMongoProgramId;
    private String programName;
    private String ucs;
    private String oldMongoUcsId;
    private Long oldPriority;
    private Integer priority;
    private List<String> conflictingEpisodes;
    private List<Song> song;

    public String getEpisodeId() {
        return episodeId;
    }

    public void setEpisodeId(String episodeId) {
        this.episodeId = episodeId;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public String getOldMongoId() {
        return oldMongoId;
    }

    public void setOldMongoId(String oldMongoId) {
        this.oldMongoId = oldMongoId;
    }

    public String getDayOfTheWeek() {
        return dayOfTheWeek;
    }

    public void setDayOfTheWeek(String dayOfTheWeek) {
        this.dayOfTheWeek = dayOfTheWeek;
    }

    public String getStart() {
        return start;
    }

    public void setStart(String start) {
        this.start = start;
    }

    public String getEnd() {
        return end;
    }

    public void setEnd(String end) {
        this.end = end;
    }

    public String getAirtimeId() {
        return airtimeId;
    }

    public void setAirtimeId(String airtimeId) {
        this.airtimeId = airtimeId;
    }

    public String getOldMongoAirtimeId() {
        return oldMongoAirtimeId;
    }

    public void setOldMongoAirtimeId(String oldMongoAirtimeId) {
        this.oldMongoAirtimeId = oldMongoAirtimeId;
    }

    public String getProgramId() {
        return programId;
    }

    public void setProgramId(String programId) {
        this.programId = programId;
    }

    public String getOldMongoProgramId() {
        return oldMongoProgramId;
    }

    public void setOldMongoProgramId(String oldMongoProgramId) {
        this.oldMongoProgramId = oldMongoProgramId;
    }

    public String getProgramName() {
        return programName;
    }

    public void setProgramName(String programName) {
        this.programName = programName;
    }

    public String getUcs() {
        return ucs;
    }

    public void setUcs(String ucs) {
        this.ucs = ucs;
    }

    public String getOldMongoUcsId() {
        return oldMongoUcsId;
    }

    public void setOldMongoUcsId(String oldMongoUcsId) {
        this.oldMongoUcsId = oldMongoUcsId;
    }

    public Long getOldPriority() {
        return oldPriority;
    }

    public void setOldPriority(Long oldPriority) {
        this.oldPriority = oldPriority;
    }

    public Integer getPriority() {
        return priority;
    }

    public void setPriority(Integer priority) {
        this.priority = priority;
    }

    public List<String> getConflictingEpisodes() {
        return conflictingEpisodes;
    }

    public void setConflictingEpisodes(List<String> conflictingEpisodes) {
        this.conflictingEpisodes = conflictingEpisodes;
    }

    public List<Song> getSong() {
        return song;
    }

    public void setSong(List<Song> song) {
        this.song = song;
    }
}
