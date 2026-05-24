package com.kuai.project.ai.deepseek;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Records important technical decisions made during development
 * Helps maintain context across sessions
 */
public class DeepSeekDecision {
    
    private String id;
    private String moduleId;
    private String title;
    private String description;
    private String decision;
    private List<String> alternatives;
    private String rationale;
    private List<String> consequences;
    private List<String> tags;
    private long timestamp;
    private String madeBy;  // Could be user or AI
    private Map<String, String> metadata;
    private DecisionStatus status;
    
    public enum DecisionStatus {
        PROPOSED,
        ACCEPTED,
        DEPRECATED,
        SUPERSEDED
    }
    
    public DeepSeekDecision() {
        this.id = UUID.randomUUID().toString();
        this.timestamp = System.currentTimeMillis();
        this.alternatives = new ArrayList<>();
        this.consequences = new ArrayList<>();
        this.tags = new ArrayList<>();
        this.metadata = new HashMap<>();
        this.status = DecisionStatus.PROPOSED;
    }
    
    public DeepSeekDecision(String moduleId, String title, String decision) {
        this();
        this.moduleId = moduleId;
        this.title = title;
        this.decision = decision;
    }
    
    // Getters and setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    
    public String getModuleId() { return moduleId; }
    public void setModuleId(String moduleId) { this.moduleId = moduleId; }
    
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    
    public String getDecision() { return decision; }
    public void setDecision(String decision) { this.decision = decision; }
    
    public List<String> getAlternatives() { return alternatives; }
    public void setAlternatives(List<String> alternatives) { this.alternatives = alternatives; }
    public void addAlternative(String alternative) { alternatives.add(alternative); }
    
    public String getRationale() { return rationale; }
    public void setRationale(String rationale) { this.rationale = rationale; }
    
    public List<String> getConsequences() { return consequences; }
    public void setConsequences(List<String> consequences) { this.consequences = consequences; }
    public void addConsequence(String consequence) { consequences.add(consequence); }
    
    public List<String> getTags() { return tags; }
    public void setTags(List<String> tags) { this.tags = tags; }
    public void addTag(String tag) { if (!tags.contains(tag)) tags.add(tag); }
    
    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }
    
    public String getMadeBy() { return madeBy; }
    public void setMadeBy(String madeBy) { this.madeBy = madeBy; }
    
    public Map<String, String> getMetadata() { return metadata; }
    public void setMetadata(Map<String, String> metadata) { this.metadata = metadata; }
    
    public DecisionStatus getStatus() { return status; }
    public void setStatus(DecisionStatus status) { this.status = status; }
    
    public String getFormattedTimestamp() {
        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm");
        return sdf.format(new java.util.Date(timestamp));
    }
    
    /**
     * Generate a readable summary of the decision
     */
    public String toSummary() {
        StringBuilder sb = new StringBuilder();
        sb.append("## Decision: ").append(title).append("\n\n");
        if (description != null && !description.isEmpty()) {
            sb.append("**Description:** ").append(description).append("\n\n");
        }
        sb.append("**Decision:** ").append(decision).append("\n\n");
        if (rationale != null && !rationale.isEmpty()) {
            sb.append("**Rationale:** ").append(rationale).append("\n\n");
        }
        if (!alternatives.isEmpty()) {
            sb.append("**Alternatives considered:**\n");
            for (String alt : alternatives) {
                sb.append("- ").append(alt).append("\n");
            }
            sb.append("\n");
        }
        if (!consequences.isEmpty()) {
            sb.append("**Consequences:**\n");
            for (String cons : consequences) {
                sb.append("- ").append(cons).append("\n");
            }
        }
        return sb.toString();
    }
}