package com.kuai.project.ai.models;

import com.kuai.project.ai.services.llm.LLMService;

/**
 * Enhanced model class to hold project configuration with multi-provider LLM support
 * and comprehensive project type categorization
 */
public class ProjectConfig {
    // Basic project information
    private String projectType;
    private String projectCategory;
    private String projectName;
    private String groupId;
    private String artifactId;
    private String version;
    private String javaVersion;
    private String buildTool;
    private String packaging;
    private String description;
    private String projectFolder;
    
    // Advanced project configuration (from our discussion)
    private String framework;
    private String frontend;
    private String apiStyle;
    private String security;
    private String database;
    
    // Feature flags
    private boolean includeDocker;
    private boolean includeKubernetes;
    private boolean includeSwagger;
    private boolean includeMetrics;
    private boolean includeTests;
    
    // Enhanced LLM configuration
    private LLMService.Provider provider;
    private String modelName;
    private String modelUrl;
    private String apiKey;
    
    // Template properties
    private String templateId;
    private String templateName;
    private String templateDescription;
    private String[] templateTags;

    public ProjectConfig() {
        this.version = "1.0.0";
        this.packaging = "jar";
        this.provider = LLMService.Provider.OLLAMA;
        this.modelName = "qwen2.5-coder:latest";
        this.modelUrl = "http://localhost:11434";
        this.javaVersion = "17";
        this.buildTool = "Maven";
        this.projectType = "Java Application";  // FIXED: Was "Spring Boot"
        this.framework = "Vanilla Java";        // FIXED: Default to Vanilla Java
        this.frontend = "None";
        this.apiStyle = "REST";
        this.security = "None";
        this.database = "None";
        this.includeTests = true;
    }

    // ===== Getters and Setters =====
    
    public String getProjectType() {
        return projectType;
    }

    public void setProjectType(String projectType) {
        this.projectType = projectType;
    }

    public String getProjectCategory() {
        return projectCategory;
    }

    public void setProjectCategory(String projectCategory) {
        this.projectCategory = projectCategory;
    }

    public String getProjectName() {
        return projectName;
    }

    public void setProjectName(String projectName) {
        this.projectName = projectName;
    }

    public String getGroupId() {
        return groupId;
    }

    public void setGroupId(String groupId) {
        this.groupId = groupId;
    }

    public String getArtifactId() {
        return artifactId;
    }

    public void setArtifactId(String artifactId) {
        this.artifactId = artifactId;
    }

    public String getVersion() {
        return version;
    }

    public void setVersion(String version) {
        this.version = version;
    }

    public String getJavaVersion() {
        return javaVersion;
    }

    public void setJavaVersion(String javaVersion) {
        this.javaVersion = javaVersion;
    }

    public String getBuildTool() {
        return buildTool;
    }

    public void setBuildTool(String buildTool) {
        this.buildTool = buildTool;
    }

    public String getPackaging() {
        return packaging;
    }

    public void setPackaging(String packaging) {
        this.packaging = packaging;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getProjectFolder() {
        return projectFolder;
    }

    public void setProjectFolder(String projectFolder) {
        this.projectFolder = projectFolder;
    }

    // Advanced configuration getters and setters
    
    public String getFramework() {
        return framework;
    }

    public void setFramework(String framework) {
        this.framework = framework;
    }

    public String getFrontend() {
        return frontend;
    }

    public void setFrontend(String frontend) {
        this.frontend = frontend;
    }

    public String getApiStyle() {
        return apiStyle;
    }

    public void setApiStyle(String apiStyle) {
        this.apiStyle = apiStyle;
    }

    public String getSecurity() {
        return security;
    }

    public void setSecurity(String security) {
        this.security = security;
    }

    public String getDatabase() {
        return database;
    }

    public void setDatabase(String database) {
        this.database = database;
    }

    // Feature flags getters and setters
    
    public boolean isIncludeDocker() {
        return includeDocker;
    }

    public void setIncludeDocker(boolean includeDocker) {
        this.includeDocker = includeDocker;
    }

    public boolean isIncludeKubernetes() {
        return includeKubernetes;
    }

    public void setIncludeKubernetes(boolean includeKubernetes) {
        this.includeKubernetes = includeKubernetes;
    }

    public boolean isIncludeSwagger() {
        return includeSwagger;
    }

    public void setIncludeSwagger(boolean includeSwagger) {
        this.includeSwagger = includeSwagger;
    }

    public boolean isIncludeMetrics() {
        return includeMetrics;
    }

    public void setIncludeMetrics(boolean includeMetrics) {
        this.includeMetrics = includeMetrics;
    }

    public boolean isIncludeTests() {
        return includeTests;
    }

    public void setIncludeTests(boolean includeTests) {
        this.includeTests = includeTests;
    }

    // Template properties getters and setters
    
    public String getTemplateId() {
        return templateId;
    }

    public void setTemplateId(String templateId) {
        this.templateId = templateId;
    }

    public String getTemplateName() {
        return templateName;
    }

    public void setTemplateName(String templateName) {
        this.templateName = templateName;
    }

    public String getTemplateDescription() {
        return templateDescription;
    }

    public void setTemplateDescription(String templateDescription) {
        this.templateDescription = templateDescription;
    }

    public String[] getTemplateTags() {
        return templateTags;
    }

    public void setTemplateTags(String[] templateTags) {
        this.templateTags = templateTags;
    }

    // LLM configuration getters and setters
    
    public LLMService.Provider getProvider() {
        return provider;
    }

    public void setProvider(LLMService.Provider provider) {
        this.provider = provider;
    }

    public String getModelName() {
        return modelName;
    }

    public void setModelName(String modelName) {
        this.modelName = modelName;
    }

    public String getModelUrl() {
        return modelUrl;
    }

    public void setModelUrl(String modelUrl) {
        this.modelUrl = modelUrl;
    }

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    /**
     * Set template information from UI selection
     */
    public void setTemplateInfo(String id, String name, String description, String[] tags) {
        this.templateId = id;
        this.templateName = name;
        this.templateDescription = description;
        this.templateTags = tags;
    }

    /**
     * Convert project configuration to a detailed prompt for the AI model
     */
    public String toPrompt() {
        StringBuilder prompt = new StringBuilder();
        
        // Add clear instructions for code generation
        prompt.append("=== ADVANCED PROJECT GENERATION REQUEST ===\n\n");
        prompt.append("CRITICAL INSTRUCTIONS:\n");
        prompt.append("1. You MUST generate ACTUAL CODE FILES, not instructions or commands\n");
        prompt.append("2. Use this EXACT format for each file:\n");
        prompt.append("   ```filename: path/to/file.ext\n");
        prompt.append("   [actual file content here]\n");
        prompt.append("   ```\n");
        prompt.append("3. Generate COMPLETE, READY-TO-USE files with all necessary imports and code\n");
        prompt.append("4. Do NOT give shell commands or manual setup steps\n\n");
        
        // Project specifications
        prompt.append("=== PROJECT SPECIFICATIONS ===\n\n");
        
        // Template-based information
        if (templateName != null && !templateName.isEmpty()) {
            prompt.append("Project Template: ").append(templateName).append("\n");
            if (templateDescription != null && !templateDescription.isEmpty()) {
                prompt.append("Template Description: ").append(templateDescription).append("\n");
            }
        }
        
        if (projectCategory != null && !projectCategory.isEmpty()) {
            prompt.append("Project Category: ").append(projectCategory).append("\n");
        }
        
        prompt.append("Project Type: ").append(projectType != null ? projectType : "Java").append("\n");

        if (projectName != null && !projectName.isEmpty()) {
            prompt.append("Project Name: ").append(projectName).append("\n");
        }
        if (groupId != null && !groupId.isEmpty()) {
            prompt.append("Group ID: ").append(groupId).append("\n");
        }
        if (artifactId != null && !artifactId.isEmpty()) {
            prompt.append("Artifact ID: ").append(artifactId).append("\n");
        }
        if (version != null && !version.isEmpty()) {
            prompt.append("Version: ").append(version).append("\n");
        }
        if (javaVersion != null && !javaVersion.isEmpty()) {
            prompt.append("Java Version: ").append(javaVersion).append("\n");
        }
        if (buildTool != null && !buildTool.isEmpty()) {
            prompt.append("Build Tool: ").append(buildTool).append("\n");
        }
        if (packaging != null && !packaging.isEmpty()) {
            prompt.append("Packaging: ").append(packaging).append("\n");
        }
        if (description != null && !description.isEmpty()) {
            prompt.append("Description: ").append(description).append("\n");
        }

        // Advanced configuration
        prompt.append("\n=== ADVANCED CONFIGURATION ===\n\n");
        prompt.append("Framework: ").append(framework != null ? framework : "Vanilla Java").append("\n");
        prompt.append("Frontend: ").append(frontend != null ? frontend : "None").append("\n");
        prompt.append("API Style: ").append(apiStyle != null ? apiStyle : "REST").append("\n");
        prompt.append("Security: ").append(security != null ? security : "None").append("\n");
        prompt.append("Database: ").append(database != null ? database : "None").append("\n");

        // Feature flags
        if (includeDocker || includeKubernetes || includeSwagger || includeMetrics || !includeTests) {
            prompt.append("\n=== FEATURES ===\n\n");
            if (includeDocker) prompt.append("- Docker support\n");
            if (includeKubernetes) prompt.append("- Kubernetes manifests\n");
            if (includeSwagger) prompt.append("- OpenAPI/Swagger documentation\n");
            if (includeMetrics) prompt.append("- Metrics and monitoring\n");
            if (!includeTests) prompt.append("- No unit tests (skip tests)\n");
        }

        // Required files based on project configuration
        prompt.append("\n=== REQUIRED FILES ===\n\n");
        prompt.append("Generate ALL of the following files:\n\n");

        String basePackagePath = groupId != null ? groupId.replace('.', '/') : "com/example";
        String mainClassName = getMainClassName();
        boolean isSpringBoot = "Spring Boot".equalsIgnoreCase(framework);  // FIXED: Only check framework
        boolean isFullStack = !"None".equalsIgnoreCase(frontend);
        boolean hasSecurity = !"None".equalsIgnoreCase(security);
        boolean hasDatabase = !"None".equalsIgnoreCase(database);
        boolean isGraphQL = "GraphQL".equalsIgnoreCase(apiStyle);
        boolean isREST = "REST".equalsIgnoreCase(apiStyle) || isSpringBoot;

        // Build files
        if ("Maven".equalsIgnoreCase(buildTool)) {
            prompt.append("1. pom.xml - Maven configuration with all necessary dependencies\n");
        } else if (buildTool != null && buildTool.contains("Gradle")) {
            String gradleExt = buildTool.contains("Kotlin") ? ".kts" : "";
            prompt.append("1. build.gradle").append(gradleExt).append(" - Gradle configuration\n");
            prompt.append("2. settings.gradle").append(gradleExt).append(" - Gradle settings\n");
        }

        // Main application files
        if (isSpringBoot) {
            prompt.append("2. src/main/java/").append(basePackagePath).append("/").append(mainClassName).append(".java - Spring Boot main class with @SpringBootApplication\n");
            prompt.append("3. src/main/resources/application.properties or application.yml - Spring Boot configuration\n");
            
            if (isREST) {
                prompt.append("4. src/main/java/").append(basePackagePath).append("/controller/HelloController.java - Example REST controller\n");
            }
            if (isGraphQL) {
                prompt.append("4. src/main/java/").append(basePackagePath).append("/graphql/GraphQLController.java - GraphQL controller\n");
                prompt.append("5. src/main/resources/graphql/schema.graphqls - GraphQL schema\n");
            }
            if (hasSecurity) {
                prompt.append("6. src/main/java/").append(basePackagePath).append("/security/SecurityConfig.java - Security configuration\n");
                if ("JWT".equalsIgnoreCase(security)) {
                    prompt.append("7. src/main/java/").append(basePackagePath).append("/security/JwtUtils.java - JWT utilities\n");
                }
            }
            if (hasDatabase) {
                prompt.append("8. src/main/java/").append(basePackagePath).append("/repository/UserRepository.java - Repository interface\n");
                prompt.append("9. src/main/java/").append(basePackagePath).append("/entity/User.java - JPA entity\n");
            }
        } else {
            // Non-Spring project
            prompt.append("2. src/main/java/").append(basePackagePath).append("/").append(mainClassName).append(".java - Main application class\n");
            if (isFullStack) {
                prompt.append("3. index.html - Main HTML file for frontend\n");
            }
        }

        // Frontend files
        if (isFullStack) {
            String frontendFramework = frontend != null ? frontend.toLowerCase() : "react";
            switch (frontendFramework) {
                case "react":
                    prompt.append("10. frontend/package.json - React dependencies\n");
                    prompt.append("11. frontend/src/App.jsx - React main component\n");
                    prompt.append("12. frontend/src/index.js - React entry point\n");
                    break;
                case "vue.js":
                    prompt.append("10. frontend/package.json - Vue.js dependencies\n");
                    prompt.append("11. frontend/src/App.vue - Vue.js main component\n");
                    prompt.append("12. frontend/src/main.js - Vue.js entry point\n");
                    break;
                case "angular":
                    prompt.append("10. angular.json - Angular configuration\n");
                    prompt.append("11. src/app/app.component.ts - Angular main component\n");
                    break;
                case "thymeleaf":
                    prompt.append("10. src/main/resources/templates/index.html - Thymeleaf template\n");
                    break;
            }
        }

        // Additional files
        if (includeTests) {
            prompt.append("13. src/test/java/").append(basePackagePath).append("/").append(mainClassName).append("Test.java - Example test\n");
            if (isSpringBoot && isREST) {
                prompt.append("14. src/test/java/").append(basePackagePath).append("/controller/HelloControllerTest.java - Controller test\n");
            }
        }

        if (includeDocker) {
            prompt.append("15. Dockerfile - Docker container configuration\n");
            if (includeKubernetes) {
                prompt.append("16. k8s/deployment.yaml - Kubernetes deployment\n");
                prompt.append("17. k8s/service.yaml - Kubernetes service\n");
            }
        }

        if (includeSwagger && isSpringBoot) {
            prompt.append("18. src/main/java/").append(basePackagePath).append("/config/SwaggerConfig.java - Swagger/OpenAPI configuration\n");
        }

        prompt.append("19. README.md - Project documentation with setup instructions\n");
        prompt.append("20. .gitignore - Git ignore file\n");

        prompt.append("\n=== CRITICAL GENERATION RULES ===\n");
        
        // Add explicit rules based on framework
        if ("Vanilla Java".equalsIgnoreCase(framework)) {
            prompt.append("⚠️ IMPORTANT: This is a VANILLA JAVA project (NOT Spring Boot)\n");
            prompt.append("- DO NOT use Spring Boot dependencies or annotations\n");
            prompt.append("- DO NOT include @SpringBootApplication, @RestController, or any Spring annotations\n");
            prompt.append("- DO NOT include spring-boot-starter dependencies in pom.xml\n");
            prompt.append("- Use simple Java with public static void main(String[] args)\n");
            prompt.append("- Keep dependencies minimal (only what's actually needed)\n");
        } else if (isSpringBoot) {
            prompt.append("⚠️ IMPORTANT: This is a SPRING BOOT project\n");
            prompt.append("- USE Spring Boot dependencies and annotations\n");
            prompt.append("- Include @SpringBootApplication on main class\n");
            prompt.append("- Use Spring Boot starters in pom.xml\n");
        }
        
        prompt.append("\n=== FINAL REMINDER ===\n");
        prompt.append("Generate COMPLETE, FUNCTIONAL code for each file.\n");
        prompt.append("Include all necessary imports, annotations, and implementations.\n");
        prompt.append("Use the exact filename format shown above.\n");
        prompt.append("RESPECT the framework setting: ").append(framework).append("\n");
        prompt.append("\nBegin generation now:\n\n");

        return prompt.toString();
    }

    /**
     * Get detailed context summary for follow-up requests
     */
    public String getContextSummary() {
        StringBuilder context = new StringBuilder();
        context.append("=== CURRENT PROJECT CONTEXT ===\n\n");
        context.append("Project: ").append(projectName).append("\n");
        context.append("Type: ").append(projectType).append("\n");
        if (templateName != null) {
            context.append("Template: ").append(templateName).append("\n");
        }
        context.append("Category: ").append(projectCategory).append("\n");
        context.append("Group: ").append(groupId).append("\n");
        context.append("Artifact: ").append(artifactId).append("\n");
        context.append("Java: ").append(javaVersion).append("\n");
        context.append("Build: ").append(buildTool).append("\n");
        context.append("\n");
        context.append("Configuration:\n");
        context.append("- Framework: ").append(framework).append("\n");
        context.append("- Frontend: ").append(frontend).append("\n");
        context.append("- API Style: ").append(apiStyle).append("\n");
        context.append("- Security: ").append(security).append("\n");
        context.append("- Database: ").append(database).append("\n");
        context.append("\n");
        context.append("Features:\n");
        context.append("- Docker: ").append(includeDocker ? "Yes" : "No").append("\n");
        context.append("- Kubernetes: ").append(includeKubernetes ? "Yes" : "No").append("\n");
        context.append("- Swagger: ").append(includeSwagger ? "Yes" : "No").append("\n");
        context.append("- Metrics: ").append(includeMetrics ? "Yes" : "No").append("\n");
        context.append("- Tests: ").append(includeTests ? "Yes" : "No").append("\n");
        context.append("\n");
        return context.toString();
    }

    /**
     * Get main class name based on artifact ID
     */
    private String getMainClassName() {
        if (artifactId == null || artifactId.isEmpty()) {
            return "Application";
        }

        // Convert artifactId to CamelCase for class name
        String[] parts = artifactId.split("[^a-zA-Z0-9]");
        StringBuilder className = new StringBuilder();
        for (String part : parts) {
            if (!part.isEmpty()) {
                className.append(Character.toUpperCase(part.charAt(0)))
                        .append(part.substring(1).toLowerCase());
            }
        }

        if (className.length() == 0) {
            return "Application";
        }

        String result = className.toString();
        
        // Add "Application" suffix if not present and it's Spring Boot
        boolean isSpring = "Spring Boot".equalsIgnoreCase(framework) || "Spring Boot".equalsIgnoreCase(projectType);
        if (isSpring && !result.endsWith("Application")) {
            result += "Application";
        }

        return result;
    }

    /**
     * Validate the configuration
     */
    public boolean isValid() {
        return projectName != null && !projectName.trim().isEmpty() &&
               groupId != null && !groupId.trim().isEmpty() &&
               artifactId != null && !artifactId.trim().isEmpty() &&
               projectFolder != null && !projectFolder.trim().isEmpty() &&
               modelName != null && !modelName.trim().isEmpty();
    }

    /**
     * Get validation error message
     */
    public String getValidationError() {
        if (projectName == null || projectName.trim().isEmpty()) {
            return "Project name is required";
        }
        if (groupId == null || groupId.trim().isEmpty()) {
            return "Group ID is required";
        }
        if (artifactId == null || artifactId.trim().isEmpty()) {
            return "Artifact ID is required";
        }
        if (projectFolder == null || projectFolder.trim().isEmpty()) {
            return "Project folder is required";
        }
        if (modelName == null || modelName.trim().isEmpty()) {
            return "Model name is required";
        }
        return null;
    }

    /**
     * Check if this is a full-stack project
     */
    public boolean isFullStack() {
        return frontend != null && !"None".equalsIgnoreCase(frontend);
    }

    /**
     * Check if this is a Spring Boot project
     */
    public boolean isSpringBoot() {
        return "Spring Boot".equalsIgnoreCase(framework) || "Spring Boot".equalsIgnoreCase(projectType);
    }

    /**
     * Check if security is enabled
     */
    public boolean hasSecurity() {
        return security != null && !"None".equalsIgnoreCase(security);
    }

    /**
     * Check if database is configured
     */
    public boolean hasDatabase() {
        return database != null && !"None".equalsIgnoreCase(database);
    }

    @Override
    public String toString() {
        return "ProjectConfig{" +
                "projectType='" + projectType + '\'' +
                ", projectCategory='" + projectCategory + '\'' +
                ", projectName='" + projectName + '\'' +
                ", groupId='" + groupId + '\'' +
                ", artifactId='" + artifactId + '\'' +
                ", version='" + version + '\'' +
                ", javaVersion='" + javaVersion + '\'' +
                ", buildTool='" + buildTool + '\'' +
                ", packaging='" + packaging + '\'' +
                ", framework='" + framework + '\'' +
                ", frontend='" + frontend + '\'' +
                ", apiStyle='" + apiStyle + '\'' +
                ", security='" + security + '\'' +
                ", database='" + database + '\'' +
                ", provider=" + provider +
                ", modelName='" + modelName + '\'' +
                '}';
    }
}