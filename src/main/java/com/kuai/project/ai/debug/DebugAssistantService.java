package com.kuai.project.ai.debug;

import com.intellij.openapi.components.Service;
import com.intellij.openapi.project.Project;

import java.util.ArrayList;
import java.util.List;

/**
 * Project-level service for debug automation
 * Manages error detection, sessions, and history
 */
@Service(Service.Level.PROJECT)
public final class DebugAssistantService {
    
    private final Project project;
    private final ErrorDetector errorDetector;
    private final List<DebugSession> sessionHistory;
    private boolean enabled = true;
    private int maxSessionHistory = 50;
    
    public DebugAssistantService(Project project) {
        this.project = project;
        this.errorDetector = new ErrorDetector(project);
        this.sessionHistory = new ArrayList<>();
        
        // Start listening for errors
        errorDetector.startListening();
    }
    
    /**
     * Get the error detector instance
     */
    public ErrorDetector getErrorDetector() {
        return errorDetector;
    }
    
    /**
     * Add a session to history
     */
    public void addSession(DebugSession session) {
        sessionHistory.add(0, session); // Add to front
        
        // Trim history if needed
        while (sessionHistory.size() > maxSessionHistory) {
            sessionHistory.remove(sessionHistory.size() - 1);
        }
    }
    
    /**
     * Get session history
     */
    public List<DebugSession> getSessionHistory() {
        return new ArrayList<>(sessionHistory);
    }
    
    /**
     * Get recent resolved sessions
     */
    public List<DebugSession> getResolvedSessions() {
        List<DebugSession> resolved = new ArrayList<>();
        for (DebugSession session : sessionHistory) {
            if (session.isResolved()) {
                resolved.add(session);
            }
        }
        return resolved;
    }
    
    /**
     * Get recent unresolved sessions
     */
    public List<DebugSession> getUnresolvedSessions() {
        List<DebugSession> unresolved = new ArrayList<>();
        for (DebugSession session : sessionHistory) {
            if (!session.isResolved()) {
                unresolved.add(session);
            }
        }
        return unresolved;
    }
    
    /**
     * Clear session history
     */
    public void clearHistory() {
        sessionHistory.clear();
    }
    
    /**
     * Get statistics
     */
    public DebugStatistics getStatistics() {
        DebugStatistics stats = new DebugStatistics();
        
        stats.totalSessions = sessionHistory.size();
        stats.resolvedSessions = 0;
        stats.unresolvedSessions = 0;
        stats.totalAttempts = 0;
        stats.successfulFirstAttempts = 0;
        
        for (DebugSession session : sessionHistory) {
            if (session.isResolved()) {
                stats.resolvedSessions++;
                if (session.getAttempts().size() == 1) {
                    stats.successfulFirstAttempts++;
                }
            } else {
                stats.unresolvedSessions++;
            }
            stats.totalAttempts += session.getAttempts().size();
        }
        
        if (stats.resolvedSessions > 0) {
            stats.successRate = (double) stats.resolvedSessions / stats.totalSessions * 100;
        }
        
        if (stats.resolvedSessions > 0) {
            stats.firstAttemptSuccessRate = 
                (double) stats.successfulFirstAttempts / stats.resolvedSessions * 100;
        }
        
        return stats;
    }
    
    /**
     * Enable/disable debug assistant
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        errorDetector.setEnabled(enabled);
    }
    
    public boolean isEnabled() {
        return enabled;
    }
    
    /**
     * Set max session history size
     */
    public void setMaxSessionHistory(int max) {
        this.maxSessionHistory = max;
    }
    
    public int getMaxSessionHistory() {
        return maxSessionHistory;
    }
    
    /**
     * Statistics about debug sessions
     */
    public static class DebugStatistics {
        public int totalSessions;
        public int resolvedSessions;
        public int unresolvedSessions;
        public int totalAttempts;
        public int successfulFirstAttempts;
        public double successRate;
        public double firstAttemptSuccessRate;
        
        @Override
        public String toString() {
            return String.format(
                "Debug Statistics:\n" +
                "Total Sessions: %d\n" +
                "Resolved: %d (%.1f%%)\n" +
                "Unresolved: %d\n" +
                "First Attempt Success: %d (%.1f%%)\n" +
                "Avg Attempts per Session: %.1f",
                totalSessions,
                resolvedSessions, successRate,
                unresolvedSessions,
                successfulFirstAttempts, firstAttemptSuccessRate,
                totalSessions > 0 ? (double) totalAttempts / totalSessions : 0.0
            );
        }
    }
}