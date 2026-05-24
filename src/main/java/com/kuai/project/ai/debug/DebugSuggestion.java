package com.kuai.project.ai.debug;

import java.util.ArrayList;
import java.util.List;

/**
 * Represents an AI-generated debugging suggestion with fix code
 */
public class DebugSuggestion {
    
    private String suggestionId;
    private String rootCauseExplanation;
    private String fixDescription;
    private String fixedCode;
    private String originalCode;
    private List<String> preventionTips;
    private List<String> alternativeApproaches;
    private int confidenceLevel; // 1-5
    private boolean applied;
    private boolean verified;
    private String verificationResult;
    
    public DebugSuggestion() {
        this.suggestionId = java.util.UUID.randomUUID().toString();
        this.preventionTips = new ArrayList<>();
        this.alternativeApproaches = new ArrayList<>();
        this.applied = false;
        this.verified = false;
    }
    
    // Getters and Setters
    public String getSuggestionId() { return suggestionId; }
    public void setSuggestionId(String suggestionId) { this.suggestionId = suggestionId; }
    
    public String getRootCauseExplanation() { return rootCauseExplanation; }
    public void setRootCauseExplanation(String rootCauseExplanation) {
        this.rootCauseExplanation = rootCauseExplanation;
    }
    
    public String getFixDescription() { return fixDescription; }
    public void setFixDescription(String fixDescription) { this.fixDescription = fixDescription; }
    
    public String getFixedCode() { return fixedCode; }
    public void setFixedCode(String fixedCode) { this.fixedCode = fixedCode; }
    
    public String getOriginalCode() { return originalCode; }
    public void setOriginalCode(String originalCode) { this.originalCode = originalCode; }
    
    public List<String> getPreventionTips() { return preventionTips; }
    public void setPreventionTips(List<String> preventionTips) { this.preventionTips = preventionTips; }
    public void addPreventionTip(String tip) { this.preventionTips.add(tip); }
    
    public List<String> getAlternativeApproaches() { return alternativeApproaches; }
    public void setAlternativeApproaches(List<String> alternativeApproaches) {
        this.alternativeApproaches = alternativeApproaches;
    }
    public void addAlternativeApproach(String approach) { this.alternativeApproaches.add(approach); }
    
    public int getConfidenceLevel() { return confidenceLevel; }
    public void setConfidenceLevel(int confidenceLevel) {
        this.confidenceLevel = Math.max(1, Math.min(5, confidenceLevel));
    }
    
    public boolean isApplied() { return applied; }
    public void setApplied(boolean applied) { this.applied = applied; }
    
    public boolean isVerified() { return verified; }
    public void setVerified(boolean verified) { this.verified = verified; }
    
    public String getVerificationResult() { return verificationResult; }
    public void setVerificationResult(String verificationResult) {
        this.verificationResult = verificationResult;
    }
    
    /**
     * Get confidence level as descriptive text
     */
    public String getConfidenceText() {
        switch (confidenceLevel) {
            case 5: return "Very High";
            case 4: return "High";
            case 3: return "Medium";
            case 2: return "Low";
            case 1: return "Very Low";
            default: return "Unknown";
        }
    }
    
    /**
     * Get confidence level as stars
     */
    public String getConfidenceStars() {
        StringBuilder stars = new StringBuilder();
        for (int i = 0; i < 5; i++) {
            stars.append(i < confidenceLevel ? "⭐" : "☆");
        }
        return stars.toString();
    }
}