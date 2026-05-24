package com.kuai.project.ai.services;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.intellij.openapi.project.Project;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Manages prompt templates for various development tasks
 * Supports built-in templates and user-defined custom templates
 */
public class TemplateManager {
    
    private static final String TEMPLATES_DIR = ".ai-templates";
    private static final String CUSTOM_TEMPLATES_FILE = "custom-templates.json";
    
    private final Project project;
    private final String templatesPath;
    private final Gson gson;
    private final Map<String, PromptTemplate> builtInTemplates;
    private final Map<String, PromptTemplate> customTemplates;
    
    /**
     * Represents a prompt template
     */
    public static class PromptTemplate {
        private String id;
        private String name;
        private String description;
        private String category;
        private String template;
        private List<String> variables;
        private Map<String, String> defaultValues;
        private boolean isBuiltIn;
        
        public PromptTemplate() {
            this.variables = new ArrayList<>();
            this.defaultValues = new HashMap<>();
            this.isBuiltIn = false;
        }
        
        public PromptTemplate(String id, String name, String description, String category, String template) {
            this();
            this.id = id;
            this.name = name;
            this.description = description;
            this.category = category;
            this.template = template;
            extractVariables();
        }
        
        /**
         * Extract variables from template (format: {{variable_name}})
         */
        private void extractVariables() {
            variables.clear();
            java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("\\{\\{([^}]+)\\}\\}");
            java.util.regex.Matcher matcher = pattern.matcher(template);
            
            while (matcher.find()) {
                String var = matcher.group(1).trim();
                if (!variables.contains(var)) {
                    variables.add(var);
                }
            }
        }
        
        /**
         * Render template with provided values
         */
        public String render(Map<String, String> values) {
            String rendered = template;
            
            for (String variable : variables) {
                String value = values.getOrDefault(variable, 
                    defaultValues.getOrDefault(variable, ""));
                rendered = rendered.replace("{{" + variable + "}}", value);
            }
            
            return rendered;
        }
        
        // Getters and setters
        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        public String getCategory() { return category; }
        public void setCategory(String category) { this.category = category; }
        public String getTemplate() { return template; }
        public void setTemplate(String template) { 
            this.template = template;
            extractVariables();
        }
        public List<String> getVariables() { return variables; }
        public Map<String, String> getDefaultValues() { return defaultValues; }
        public boolean isBuiltIn() { return isBuiltIn; }
        public void setBuiltIn(boolean builtIn) { isBuiltIn = builtIn; }
    }
    
    public TemplateManager(Project project) {
        this.project = project;
        this.templatesPath = project.getBasePath() + File.separator + TEMPLATES_DIR;
        this.gson = new GsonBuilder().setPrettyPrinting().create();
        this.builtInTemplates = new LinkedHashMap<>();
        this.customTemplates = new LinkedHashMap<>();
        
        // Create templates directory
        try {
            Files.createDirectories(Paths.get(templatesPath));
        } catch (IOException e) {
            System.err.println("Failed to create templates directory: " + e.getMessage());
        }
        
        initializeBuiltInTemplates();
        loadCustomTemplates();
    }
    
    /**
     * Initialize built-in templates
     */
    private void initializeBuiltInTemplates() {
        // Code Generation Templates
        addBuiltInTemplate("java-class", "Create Java Class", 
            "Generate a Java class with specified functionality",
            "Code Generation",
            "Create a Java class named {{class_name}} that {{functionality}}.\n\n" +
            "Requirements:\n" +
            "- Follow Java best practices\n" +
            "- Include proper JavaDoc comments\n" +
            "- Add appropriate access modifiers\n" +
            "- Include constructors, getters, and setters as needed\n" +
            "{{additional_requirements}}");
        
        addBuiltInTemplate("rest-api", "Create REST API",
            "Generate a REST API endpoint with Spring Boot",
            "Code Generation",
            "Create a REST API endpoint for {{resource_name}}.\n\n" +
            "Requirements:\n" +
            "- Use Spring Boot @RestController\n" +
            "- Implement CRUD operations: {{operations}}\n" +
            "- Add proper HTTP status codes\n" +
            "- Include request validation\n" +
            "- Add error handling\n" +
            "{{additional_requirements}}");
        
        addBuiltInTemplate("unit-test", "Generate Unit Tests",
            "Create comprehensive unit tests for a class",
            "Testing",
            "Generate comprehensive unit tests for the following class:\n\n" +
            "```java\n{{class_code}}```\n\n" +
            "Requirements:\n" +
            "- Use JUnit 5\n" +
            "- Test all public methods\n" +
            "- Include edge cases and error scenarios\n" +
            "- Use Mockito for mocking dependencies\n" +
            "- Aim for {{coverage}}% code coverage");
        
        // Code Review Templates
        addBuiltInTemplate("code-review", "Code Review",
            "Perform a thorough code review",
            "Code Review",
            "Please review the following code:\n\n" +
            "```{{language}}\n{{code}}```\n\n" +
            "Focus on:\n" +
            "- Code quality and readability\n" +
            "- Potential bugs and issues\n" +
            "- Performance improvements\n" +
            "- Security concerns\n" +
            "- Best practices\n" +
            "{{additional_focus}}");
        
        addBuiltInTemplate("refactor", "Refactoring Suggestions",
            "Suggest refactoring improvements",
            "Code Review",
            "Analyze this code and suggest refactoring improvements:\n\n" +
            "```{{language}}\n{{code}}```\n\n" +
            "Consider:\n" +
            "- Design patterns\n" +
            "- SOLID principles\n" +
            "- Code duplication\n" +
            "- Naming conventions\n" +
            "- Simplification opportunities");
        
        // Documentation Templates
        addBuiltInTemplate("javadoc", "Generate JavaDoc",
            "Generate comprehensive JavaDoc documentation",
            "Documentation",
            "Generate comprehensive JavaDoc documentation for:\n\n" +
            "```java\n{{code}}```\n\n" +
            "Include:\n" +
            "- Class/method description\n" +
            "- @param tags with descriptions\n" +
            "- @return tag\n" +
            "- @throws tags for exceptions\n" +
            "- Usage examples where appropriate");
        
        addBuiltInTemplate("readme", "Generate README",
            "Create a comprehensive README file",
            "Documentation",
            "Create a comprehensive README.md file for a {{project_type}} project.\n\n" +
            "Project details:\n" +
            "- Name: {{project_name}}\n" +
            "- Description: {{description}}\n" +
            "- Key features: {{features}}\n\n" +
            "Include:\n" +
            "- Project overview\n" +
            "- Installation instructions\n" +
            "- Usage examples\n" +
            "- Configuration\n" +
            "- Contributing guidelines\n" +
            "- License information");
        
        // Bug Fix Templates
        addBuiltInTemplate("debug", "Debug Issue",
            "Help debug a specific issue",
            "Bug Fix",
            "I'm encountering the following issue:\n\n" +
            "Error message: {{error_message}}\n\n" +
            "Code:\n```{{language}}\n{{code}}```\n\n" +
            "Context: {{context}}\n\n" +
            "Please help:\n" +
            "- Identify the root cause\n" +
            "- Suggest a fix\n" +
            "- Explain why it happened\n" +
            "- Recommend prevention strategies");
        
        addBuiltInTemplate("fix-bug", "Fix Bug",
            "Provide a fix for a specific bug",
            "Bug Fix",
            "There's a bug in this code:\n\n" +
            "```{{language}}\n{{code}}```\n\n" +
            "Bug description: {{bug_description}}\n" +
            "Expected behavior: {{expected}}\n" +
            "Actual behavior: {{actual}}\n\n" +
            "Please provide:\n" +
            "- Fixed code\n" +
            "- Explanation of the fix\n" +
            "- Test cases to verify the fix");
        
        // Architecture Templates
        addBuiltInTemplate("architecture", "Design Architecture",
            "Design system architecture",
            "Architecture",
            "Design a {{architecture_type}} architecture for:\n\n" +
            "Requirements:\n{{requirements}}\n\n" +
            "Constraints:\n{{constraints}}\n\n" +
            "Please provide:\n" +
            "- High-level architecture diagram (text description)\n" +
            "- Component breakdown\n" +
            "- Technology recommendations\n" +
            "- Scalability considerations\n" +
            "- Security considerations");
        
        addBuiltInTemplate("database-schema", "Design Database Schema",
            "Design a database schema",
            "Architecture",
            "Design a database schema for: {{domain}}\n\n" +
            "Requirements:\n{{requirements}}\n\n" +
            "Include:\n" +
            "- Table definitions\n" +
            "- Primary and foreign keys\n" +
            "- Indexes\n" +
            "- Relationships\n" +
            "- Sample queries\n" +
            "Database type: {{db_type}}");
        
        // Explanation Templates
        addBuiltInTemplate("explain-code", "Explain Code",
            "Explain how code works",
            "Explanation",
            "Please explain how this code works:\n\n" +
            "```{{language}}\n{{code}}```\n\n" +
            "Provide:\n" +
            "- Step-by-step explanation\n" +
            "- Key concepts used\n" +
            "- Complexity analysis\n" +
            "- Common use cases\n" +
            "Audience level: {{level}}");
        
        addBuiltInTemplate("explain-algorithm", "Explain Algorithm",
            "Explain an algorithm or data structure",
            "Explanation",
            "Explain the {{algorithm_name}} algorithm.\n\n" +
            "Include:\n" +
            "- How it works\n" +
            "- Time and space complexity\n" +
            "- Use cases\n" +
            "- Advantages and disadvantages\n" +
            "- Implementation example in {{language}}\n" +
            "- Comparison with alternative approaches");
        
        // Conversion Templates
        addBuiltInTemplate("convert-language", "Convert Code Language",
            "Convert code from one language to another",
            "Conversion",
            "Convert this {{source_language}} code to {{target_language}}:\n\n" +
            "```{{source_language}}\n{{code}}```\n\n" +
            "Requirements:\n" +
            "- Maintain functionality\n" +
            "- Use idiomatic {{target_language}} patterns\n" +
            "- Add comments explaining language-specific differences\n" +
            "- Optimize for {{target_language}} best practices");
        
        // SQL Templates
        addBuiltInTemplate("sql-query", "Generate SQL Query",
            "Generate SQL query for specific requirements",
            "Database",
            "Generate a SQL query for: {{requirement}}\n\n" +
            "Schema:\n{{schema}}\n\n" +
            "Requirements:\n" +
            "- Optimize for performance\n" +
            "- Include appropriate indexes suggestions\n" +
            "- Add comments explaining the query\n" +
            "- Consider edge cases\n" +
            "Database: {{database_type}}");
        
        // Performance Templates
        addBuiltInTemplate("optimize", "Optimize Code",
            "Suggest performance optimizations",
            "Performance",
            "Analyze and optimize this code for performance:\n\n" +
            "```{{language}}\n{{code}}```\n\n" +
            "Focus on:\n" +
            "- Time complexity reduction\n" +
            "- Memory usage optimization\n" +
            "- I/O efficiency\n" +
            "- Caching opportunities\n" +
            "- Parallel processing\n" +
            "Target: {{performance_goal}}");
        
        // Security Templates
        addBuiltInTemplate("security-review", "Security Review",
            "Review code for security vulnerabilities",
            "Security",
            "Review this code for security vulnerabilities:\n\n" +
            "```{{language}}\n{{code}}```\n\n" +
            "Check for:\n" +
            "- SQL injection\n" +
            "- XSS vulnerabilities\n" +
            "- Authentication/authorization issues\n" +
            "- Data validation\n" +
            "- Sensitive data exposure\n" +
            "- OWASP Top 10 vulnerabilities");
    }
    
    /**
     * Add a built-in template
     */
    private void addBuiltInTemplate(String id, String name, String description, 
                                     String category, String template) {
        PromptTemplate pt = new PromptTemplate(id, name, description, category, template);
        pt.setBuiltIn(true);
        builtInTemplates.put(id, pt);
    }
    
    /**
     * Load custom templates from disk
     */
    private void loadCustomTemplates() {
        Path filePath = Paths.get(templatesPath, CUSTOM_TEMPLATES_FILE);
        
        if (!Files.exists(filePath)) {
            return;
        }
        
        try {
            String json = new String(Files.readAllBytes(filePath));
            java.lang.reflect.Type type = new com.google.gson.reflect.TypeToken<Map<String, PromptTemplate>>(){}.getType();
            Map<String, PromptTemplate> loaded = gson.fromJson(json, type);
            
            if (loaded != null) {
                customTemplates.putAll(loaded);
            }
        } catch (IOException e) {
            System.err.println("Failed to load custom templates: " + e.getMessage());
        }
    }
    
    /**
     * Save custom templates to disk
     */
    public void saveCustomTemplates() throws IOException {
        Path filePath = Paths.get(templatesPath, CUSTOM_TEMPLATES_FILE);
        String json = gson.toJson(customTemplates);
        Files.write(filePath, json.getBytes());
    }
    
    /**
     * Get all templates
     */
    public List<PromptTemplate> getAllTemplates() {
        List<PromptTemplate> all = new ArrayList<>();
        all.addAll(builtInTemplates.values());
        all.addAll(customTemplates.values());
        return all;
    }
    
    /**
     * Get templates by category
     */
    public List<PromptTemplate> getTemplatesByCategory(String category) {
        return getAllTemplates().stream()
            .filter(t -> category.equals(t.getCategory()))
            .collect(Collectors.toList());
    }
    
    /**
     * Get all categories
     */
    public List<String> getCategories() {
        return getAllTemplates().stream()
            .map(PromptTemplate::getCategory)
            .distinct()
            .sorted()
            .collect(Collectors.toList());
    }
    
    /**
     * Get template by ID
     */
    public PromptTemplate getTemplate(String id) {
        PromptTemplate template = builtInTemplates.get(id);
        if (template == null) {
            template = customTemplates.get(id);
        }
        return template;
    }
    
    /**
     * Add or update custom template
     */
    public void saveTemplate(PromptTemplate template) throws IOException {
        if (template.getId() == null || template.getId().isEmpty()) {
            template.setId(UUID.randomUUID().toString());
        }
        
        template.setBuiltIn(false);
        customTemplates.put(template.getId(), template);
        saveCustomTemplates();
    }
    
    /**
     * Delete custom template
     */
    public void deleteTemplate(String id) throws IOException {
        PromptTemplate template = getTemplate(id);
        if (template != null && !template.isBuiltIn()) {
            customTemplates.remove(id);
            saveCustomTemplates();
        } else if (template != null && template.isBuiltIn()) {
            throw new IllegalArgumentException("Cannot delete built-in template");
        }
    }
    
    /**
     * Duplicate a template (creates a custom copy)
     */
    public PromptTemplate duplicateTemplate(String id, String newName) throws IOException {
        PromptTemplate original = getTemplate(id);
        if (original == null) {
            throw new IllegalArgumentException("Template not found: " + id);
        }
        
        PromptTemplate copy = new PromptTemplate(
            UUID.randomUUID().toString(),
            newName,
            original.getDescription(),
            original.getCategory(),
            original.getTemplate()
        );
        copy.getDefaultValues().putAll(original.getDefaultValues());
        
        saveTemplate(copy);
        return copy;
    }
    
    /**
     * Search templates
     */
    public List<PromptTemplate> searchTemplates(String query) {
        String lowerQuery = query.toLowerCase();
        return getAllTemplates().stream()
            .filter(t -> 
                t.getName().toLowerCase().contains(lowerQuery) ||
                t.getDescription().toLowerCase().contains(lowerQuery) ||
                t.getCategory().toLowerCase().contains(lowerQuery)
            )
            .collect(Collectors.toList());
    }
    
    /**
     * Export template to file
     */
    public void exportTemplate(String id, String filePath) throws IOException {
        PromptTemplate template = getTemplate(id);
        if (template == null) {
            throw new IllegalArgumentException("Template not found: " + id);
        }
        
        String json = gson.toJson(template);
        Files.write(Paths.get(filePath), json.getBytes());
    }
    
    /**
     * Import template from file
     */
    public PromptTemplate importTemplate(String filePath) throws IOException {
        String json = new String(Files.readAllBytes(Paths.get(filePath)));
        PromptTemplate template = gson.fromJson(json, PromptTemplate.class);
        
        // Generate new ID to avoid conflicts
        template.setId(UUID.randomUUID().toString());
        template.setBuiltIn(false);
        
        saveTemplate(template);
        return template;
    }
}