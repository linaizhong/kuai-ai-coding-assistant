package com.kuai.project.ai.debug;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * Tracks a debugging session with multiple attempts
 */
public class DebugSession {
    
    private String sessionId;
    private ErrorContext errorContext;
    private List<DebugAttempt> attempts;
    private long startTime;
    private long endTime;
    private boolean resolved;
    private int maxAttempts = 3;
    
    public static class DebugAttempt {
        private int attemptNumber;
        private DebugSuggestion suggestion;
        private boolean applied;
        private boolean verified;
        private String verificationResult;
        private long timestamp;
        
        public DebugAttempt(int attemptNumber, DebugSuggestion suggestion) {
            this.attemptNumber = attemptNumber;
            this.suggestion = suggestion;
            this.timestamp = System.currentTimeMillis();
        }
        
        // Getters and setters
        public int getAttemptNumber() { return attemptNumber; }
        public DebugSuggestion getSuggestion() { return suggestion; }
        public boolean isApplied() { return applied; }
        public void setApplied(boolean applied) { this.applied = applied; }
        public boolean isVerified() { return verified; }
        public void setVerified(boolean verified) { this.verified = verified; }
        public String getVerificationResult() { return verificationResult; }
        public void setVerificationResult(String verificationResult) {
            this.verificationResult = verificationResult;
        }
        public long getTimestamp() { return timestamp; }
    }
    
    public DebugSession(ErrorContext errorContext) {
        this.sessionId = java.util.UUID.randomUUID().toString();
        this.errorContext = errorContext;
        this.attempts = new ArrayList<>();
        this.startTime = System.currentTimeMillis();
        this.resolved = false;
    }
    
    /**
     * Add a new debug attempt
     */
    public DebugAttempt addAttempt(DebugSuggestion suggestion) {
        DebugAttempt attempt = new DebugAttempt(attempts.size() + 1, suggestion);
        attempts.add(attempt);
        return attempt;
    }
    
    /**
     * Mark the session as resolved
     */
    public void markResolved() {
        this.resolved = true;
        this.endTime = System.currentTimeMillis();
    }
    
    /**
     * Check if we've reached max attempts
     */
    public boolean hasReachedMaxAttempts() {
        return attempts.size() >= maxAttempts;
    }
    
    /**
     * Get the last attempt
     */
    public DebugAttempt getLastAttempt() {
        return attempts.isEmpty() ? null : attempts.get(attempts.size() - 1);
    }
    
    /**
     * Get session duration in seconds
     */
    public long getDurationSeconds() {
        long end = resolved ? endTime : System.currentTimeMillis();
        return (end - startTime) / 1000;
    }
    
    /**
     * Export session report as markdown
     */
    public String exportReport() {
        StringBuilder report = new StringBuilder();
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        
        report.append("# Debug Session Report\n\n");
        report.append("**Session ID:** ").append(sessionId).append("\n");
        report.append("**Date:** ").append(dateFormat.format(new Date(startTime))).append("\n");
        report.append("**Duration:** ").append(getDurationSeconds()).append(" seconds\n");
        report.append("**Status:** ").append(resolved ? "✅ Resolved" : "❌ Unresolved").append("\n\n");
        
        report.append("---\n\n");
        
        report.append("## Error Information\n\n");
        report.append("**Type:** ").append(errorContext.getErrorType().getDisplayName()).append("\n");
        report.append("**Message:** ").append(errorContext.getErrorMessage()).append("\n");
        if (errorContext.getFileName() != null) {
            report.append("**Location:** ").append(errorContext.getFileName());
            if (errorContext.getErrorLine() > 0) {
                report.append(":").append(errorContext.getErrorLine());
            }
            report.append("\n");
        }
        report.append("\n");
        
        if (errorContext.getProblemCode() != null) {
            report.append("**Problematic Code:**\n");
            report.append("```java\n");
            report.append(errorContext.getProblemCode()).append("\n");
            report.append("```\n\n");
        }
        
        report.append("---\n\n");
        
        report.append("## Debug Attempts\n\n");
        for (DebugAttempt attempt : attempts) {
            report.append("### Attempt ").append(attempt.getAttemptNumber()).append("\n\n");
            
            DebugSuggestion suggestion = attempt.getSuggestion();
            
            report.append("**Root Cause:**\n");
            report.append(suggestion.getRootCauseExplanation()).append("\n\n");
            
            report.append("**Fix Description:**\n");
            report.append(suggestion.getFixDescription()).append("\n\n");
            
            report.append("**Fixed Code:**\n");
            report.append("```java\n");
            report.append(suggestion.getFixedCode()).append("\n");
            report.append("```\n\n");
            
            report.append("**Confidence:** ").append(suggestion.getConfidenceStars()).append(" (")
                  .append(suggestion.getConfidenceText()).append(")\n\n");
            
            report.append("**Applied:** ").append(attempt.isApplied() ? "Yes" : "No").append("\n");
            report.append("**Verified:** ").append(attempt.isVerified() ? "Yes" : "No").append("\n");
            if (attempt.getVerificationResult() != null) {
                report.append("**Result:** ").append(attempt.getVerificationResult()).append("\n");
            }
            report.append("\n");
            
            if (!suggestion.getPreventionTips().isEmpty()) {
                report.append("**Prevention Tips:**\n");
                for (String tip : suggestion.getPreventionTips()) {
                    report.append("- ").append(tip).append("\n");
                }
                report.append("\n");
            }
            
            report.append("---\n\n");
        }
        
        report.append("## Summary\n\n");
        report.append("- **Total Attempts:** ").append(attempts.size()).append("\n");
        report.append("- **Resolution:** ").append(resolved ? "Error was resolved" : "Error remains unresolved").append("\n");
        if (resolved && getLastAttempt() != null) {
            report.append("- **Successful Fix:** Attempt #").append(getLastAttempt().getAttemptNumber()).append("\n");
        }
        
        return report.toString();
    }
    
    // Getters and setters
    public String getSessionId() { return sessionId; }
    public ErrorContext getErrorContext() { return errorContext; }
    public List<DebugAttempt> getAttempts() { return attempts; }
    public long getStartTime() { return startTime; }
    public long getEndTime() { return endTime; }
    public boolean isResolved() { return resolved; }
    public void setResolved(boolean resolved) { this.resolved = resolved; }
    public int getMaxAttempts() { return maxAttempts; }
    public void setMaxAttempts(int maxAttempts) { this.maxAttempts = maxAttempts; }
}