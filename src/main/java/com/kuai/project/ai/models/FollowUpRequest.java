package com.kuai.project.ai.models;

/**
 * Enhanced model for follow-up requests with better context handling
 */
public class FollowUpRequest {
    private String requestText;
    private boolean includeContext;
    private String projectContext; // Optional minimal context
    private ProjectConfig projectConfig; // Reference to original project config
    
    public FollowUpRequest(String requestText, boolean includeContext) {
        this.requestText = requestText;
        this.includeContext = includeContext;
    }
    
    public FollowUpRequest(String requestText, boolean includeContext, ProjectConfig projectConfig) {
        this.requestText = requestText;
        this.includeContext = includeContext;
        this.projectConfig = projectConfig;
    }
    
    /**
     * Convert to prompt for AI model with enhanced context
     */
    public String toPrompt(String projectContext) {
        StringBuilder prompt = new StringBuilder();
        
        if (includeContext) {
            prompt.append("=== FOLLOW-UP REQUEST ===\n\n");
            prompt.append("CONTEXT: You are modifying/extending an existing project.\n\n");
            
            if (projectConfig != null) {
                // Add detailed context from project config
                prompt.append("=== PROJECT DETAILS ===\n\n");
                prompt.append(projectConfig.getContextSummary());
                
                // Add architecture context
                prompt.append("=== ARCHITECTURE CONTEXT ===\n\n");
                if (projectConfig.isSpringBoot()) {
                    prompt.append("This is a Spring Boot application.\n");
                }
                if (projectConfig.isFullStack()) {
                    prompt.append("This is a full-stack application with " + projectConfig.getFrontend() + " frontend.\n");
                }
                if (projectConfig.hasSecurity()) {
                    prompt.append("Security is configured using " + projectConfig.getSecurity() + ".\n");
                }
                if (projectConfig.hasDatabase()) {
                    prompt.append("Database is " + projectConfig.getDatabase() + ".\n");
                }
                prompt.append("\n");
            } else if (projectContext != null && !projectContext.trim().isEmpty()) {
                prompt.append("=== EXISTING CONTEXT ===\n");
                prompt.append(projectContext);
                prompt.append("\n\n");
            }
        }
        
        prompt.append("=== REQUEST ===\n");
        prompt.append(requestText);
        prompt.append("\n\n=== INSTRUCTIONS ===\n");
        prompt.append("Please generate the necessary code changes or additions.\n");
        prompt.append("For each file, use the exact format:\n");
        prompt.append("```filename: path/to/file.ext\n");
        prompt.append("[actual file content here]\n");
        prompt.append("```\n");
        prompt.append("If modifying existing files, show the complete updated file content.\n");
        prompt.append("=== END REQUEST ===\n");
        
        return prompt.toString();
    }
    
    /**
     * Get context from project config if available
     */
    public String getProjectContext() {
        if (projectConfig != null) {
            return projectConfig.getContextSummary();
        }
        return projectContext;
    }
    
    // Getters and setters
    public String getRequestText() {
        return requestText;
    }
    
    public void setRequestText(String requestText) {
        this.requestText = requestText;
    }
    
    public boolean isIncludeContext() {
        return includeContext;
    }
    
    public void setIncludeContext(boolean includeContext) {
        this.includeContext = includeContext;
    }
    
    public void setProjectContext(String projectContext) {
        this.projectContext = projectContext;
    }
    
    public ProjectConfig getProjectConfig() {
        return projectConfig;
    }
    
    public void setProjectConfig(ProjectConfig projectConfig) {
        this.projectConfig = projectConfig;
    }
}