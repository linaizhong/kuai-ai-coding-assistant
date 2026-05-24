package com.kuai.project.ai.deepseek;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Represents a development module/session in DeepSeek project management
 * Each module has its own conversation context and summaries
 */
public class DeepSeekModule {
    
    private String id;
    private String name;
    private String description;
    private long createdAt;
    private long lastActiveAt;
    private int messageCount;
    private int estimatedTokens;
    private String summary;
    private List<String> tags;
    private Map<String, Object> metadata;
    private ModuleStatus status;
    
    public enum ModuleStatus {
        ACTIVE,
        COMPLETED,
        ARCHIVED,
        PAUSED
    }
    
    public DeepSeekModule() {
        this.id = UUID.randomUUID().toString();
        this.createdAt = System.currentTimeMillis();
        this.lastActiveAt = this.createdAt;
        this.tags = new ArrayList<>();
        this.metadata = new HashMap<>();
        this.status = ModuleStatus.ACTIVE;
        this.messageCount = 0;
        this.estimatedTokens = 0;
    }
    
    public DeepSeekModule(String name, String description) {
        this();
        this.name = name;
        this.description = description;
    }
    
    // Getters and setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    
    public long getCreatedAt() { return createdAt; }
    public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }
    
    public long getLastActiveAt() { return lastActiveAt; }
    public void setLastActiveAt(long lastActiveAt) { this.lastActiveAt = lastActiveAt; }
    
    public int getMessageCount() { return messageCount; }
    public void setMessageCount(int messageCount) { this.messageCount = messageCount; }
    public void incrementMessageCount() { this.messageCount++; }
    
    public int getEstimatedTokens() { return estimatedTokens; }
    public void setEstimatedTokens(int estimatedTokens) { this.estimatedTokens = estimatedTokens; }
    public void addEstimatedTokens(int tokens) { this.estimatedTokens += tokens; }
    
    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }
    
    public List<String> getTags() { return tags; }
    public void setTags(List<String> tags) { this.tags = tags; }
    public void addTag(String tag) { if (!tags.contains(tag)) tags.add(tag); }
    
    public Map<String, Object> getMetadata() { return metadata; }
    public void setMetadata(Map<String, Object> metadata) { this.metadata = metadata; }
    
    public ModuleStatus getStatus() { return status; }
    public void setStatus(ModuleStatus status) { this.status = status; }
    
    public String getFormattedLastActive() {
        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm");
        return sdf.format(new java.util.Date(lastActiveAt));
    }
    
    @Override
    public String toString() {
        return "DeepSeekModule{" +
                "name='" + name + '\'' +
                ", status=" + status +
                ", messages=" + messageCount +
                ", tokens=" + estimatedTokens +
                '}';
    }
}