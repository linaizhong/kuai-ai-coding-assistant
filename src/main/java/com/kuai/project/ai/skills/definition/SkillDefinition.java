package com.kuai.project.ai.skills.definition;

import java.util.List;
import java.util.Map;

/**
 * Represents a skill defined in JSON/YAML
 */
public class SkillDefinition {
    private String id;
    private String name;
    private String description;
    private String category;
    private String complexity;
    private List<String> tags;
    private String template;
    private List<ParameterDefinition> parameters;
    private ContextRequirements contextRequirements;
    private OutputHandling outputHandling;
    
    // Getters and setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    
    public String getComplexity() { return complexity; }
    public void setComplexity(String complexity) { this.complexity = complexity; }
    
    public List<String> getTags() { return tags; }
    public void setTags(List<String> tags) { this.tags = tags; }
    
    public String getTemplate() { return template; }
    public void setTemplate(String template) { this.template = template; }
    
    public List<ParameterDefinition> getParameters() { return parameters; }
    public void setParameters(List<ParameterDefinition> parameters) { this.parameters = parameters; }
    
    public ContextRequirements getContextRequirements() { return contextRequirements; }
    public void setContextRequirements(ContextRequirements contextRequirements) { this.contextRequirements = contextRequirements; }
    
    public OutputHandling getOutputHandling() { return outputHandling; }
    public void setOutputHandling(OutputHandling outputHandling) { this.outputHandling = outputHandling; }
    
    /**
     * Parameter definition for skills
     */
    public static class ParameterDefinition {
        private String name;
        private String displayName;
        private String type; // STRING, TEXT, NUMBER, BOOLEAN, ENUM, CODE_SELECTION
        private String description;
        private List<String> options;
        private String defaultValue;
        private boolean required;
        
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        
        public String getDisplayName() { return displayName; }
        public void setDisplayName(String displayName) { this.displayName = displayName; }
        
        public String getType() { return type; }
        public void setType(String type) { this.type = type; }
        
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        
        public List<String> getOptions() { return options; }
        public void setOptions(List<String> options) { this.options = options; }
        
        public String getDefaultValue() { return defaultValue; }
        public void setDefaultValue(String defaultValue) { this.defaultValue = defaultValue; }
        
        public boolean isRequired() { return required; }
        public void setRequired(boolean required) { this.required = required; }
    }
    
    /**
     * Context requirements for skill applicability
     */
    public static class ContextRequirements {
        private boolean requiresSelection;
        private List<String> allowedLanguages;
        private int minSelectionLength;
        private boolean requiresProject;
        
        public boolean isRequiresSelection() { return requiresSelection; }
        public void setRequiresSelection(boolean requiresSelection) { this.requiresSelection = requiresSelection; }
        
        public List<String> getAllowedLanguages() { return allowedLanguages; }
        public void setAllowedLanguages(List<String> allowedLanguages) { this.allowedLanguages = allowedLanguages; }
        
        public int getMinSelectionLength() { return minSelectionLength; }
        public void setMinSelectionLength(int minSelectionLength) { this.minSelectionLength = minSelectionLength; }
        
        public boolean isRequiresProject() { return requiresProject; }
        public void setRequiresProject(boolean requiresProject) { this.requiresProject = requiresProject; }
    }
    
    /**
     * Output handling configuration
     */
    public static class OutputHandling {
        private String type; // text, code, file, multiple
        private boolean insertAtCursor;
        private String fileExtension;
        private String fileNamePattern;
        
        public String getType() { return type; }
        public void setType(String type) { this.type = type; }
        
        public boolean isInsertAtCursor() { return insertAtCursor; }
        public void setInsertAtCursor(boolean insertAtCursor) { this.insertAtCursor = insertAtCursor; }
        
        public String getFileExtension() { return fileExtension; }
        public void setFileExtension(String fileExtension) { this.fileExtension = fileExtension; }
        
        public String getFileNamePattern() { return fileNamePattern; }
        public void setFileNamePattern(String fileNamePattern) { this.fileNamePattern = fileNamePattern; }
    }
}