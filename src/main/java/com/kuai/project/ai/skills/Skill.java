package com.kuai.project.ai.skills;

import com.kuai.project.ai.services.llm.StreamController;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Core skill interface - each skill represents a specific capability
 */
public interface Skill {
    
    /**
     * Unique identifier for the skill
     */
    String getId();
    
    /**
     * Human-readable name
     */
    String getName();
    
    /**
     * Detailed description of what the skill does
     */
    String getDescription();
    
    /**
     * Category for organization
     */
    SkillCategory getCategory();
    
    /**
     * Execute the skill with given context
     */
    CompletableFuture<SkillResult> execute(SkillContext context, StreamController controller);
    
    /**
     * Check if this skill can handle the current context
     */
    boolean isApplicable(SkillContext context);
    
    /**
     * Get required parameters (for UI generation)
     */
    List<SkillParameter> getRequiredParameters();
}