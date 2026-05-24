package com.kuai.project.ai.skills.debugging;

import com.kuai.project.ai.skills.SkillContext;

/**
 * Helper methods for SkillContext parameter access
 * Add these methods to SkillContext if they don't exist
 */
public class SkillContextHelper {
    
    /**
     * Get boolean parameter value
     */
    public static boolean getParameterAsBoolean(SkillContext context, String name, boolean defaultValue) {
        Object value = context.getParameter(name, defaultValue);
        if (value == null) return defaultValue;
        
        if (value instanceof Boolean) {
            return (Boolean) value;
        }
        
        if (value instanceof String) {
            return Boolean.parseBoolean((String) value);
        }
        
        return defaultValue;
    }
    
    /**
     * Get string parameter value
     */
    public static String getParameterAsString(SkillContext context, String name, String defaultValue) {
        Object value = context.getParameter(name, defaultValue);
        if (value == null) return defaultValue;
        
        return value.toString();
    }
    
    /**
     * Get integer parameter value
     */
    public static int getParameterAsInt(SkillContext context, String name, int defaultValue) {
        Object value = context.getParameter(name, defaultValue);
        if (value == null) return defaultValue;
        
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        
        if (value instanceof String) {
            try {
                return Integer.parseInt((String) value);
            } catch (NumberFormatException e) {
                return defaultValue;
            }
        }
        
        return defaultValue;
    }
}