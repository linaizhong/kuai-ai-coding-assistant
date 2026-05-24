package com.kuai.project.ai.skills;

import com.intellij.openapi.project.Project;
import com.kuai.project.ai.services.TemplateManager;
import com.kuai.project.ai.services.llm.LLMService;
import com.kuai.project.ai.services.llm.LLMServiceFactory;
import com.kuai.project.ai.services.llm.StreamController;
import com.kuai.project.ai.services.ConversationManager;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Abstract base class for skills with common functionality
 */
public abstract class BaseSkill implements Skill {
    
    protected final Project project;
    protected final LLMServiceFactory llmFactory;
    protected final TemplateManager templateManager;
    protected final ConversationManager conversationManager;
    protected final String id;
    protected final String name;
    protected final String description;
    protected final SkillCategory category;
    protected final String[] tags;
    
    protected BaseSkill(Project project, String id, String name, String description,
                       SkillCategory category, String... tags) {
        this.project = project;
        this.llmFactory = new LLMServiceFactory(project);
        this.templateManager = new TemplateManager(project);
        this.conversationManager = new ConversationManager(project);
        this.id = id;
        this.name = name;
        this.description = description;
        this.category = category;
        this.tags = tags;
    }
    
    @Override
    public String getId() { return id; }
    
    @Override
    public String getName() { return name; }
    
    @Override
    public String getDescription() { return description; }
    
    @Override
    public SkillCategory getCategory() { return category; }
    
    @Override
    public List<SkillParameter> getRequiredParameters() {
        return new ArrayList<>(); // Default no parameters
    }
    
    @Override
    public boolean isApplicable(SkillContext context) {
        return true; // Default - always applicable
    }
    
    /**
     * Helper to build prompt with context
     */
    protected String buildPromptWithContext(String basePrompt, SkillContext context) {
        StringBuilder fullPrompt = new StringBuilder();
        
        // Add context from editor selection if available
        if (context.getSelectedText() != null && !context.getSelectedText().isEmpty()) {
            fullPrompt.append("Selected code:\n```")
                .append(context.getLanguage() != null ? context.getLanguage() : "java")
                .append("\n")
                .append(context.getSelectedText())
                .append("\n```\n\n");
        }
        
        // Add project config if available
        if (context.getProjectConfig() != null) {
            fullPrompt.append("Project context:\n")
                .append(context.getProjectConfig().getContextSummary())
                .append("\n");
        }
        
        fullPrompt.append(basePrompt);
        
        return fullPrompt.toString();
    }
    
    /**
     * Helper to get LLM service
     */
    protected LLMService getLLMService() {
        return llmFactory.getCurrentService();
    }
    
    /**
     * Execute LLM call with streaming
     */
    protected CompletableFuture<String> executeLLM(String prompt, StreamController controller) {
        CompletableFuture<String> future = new CompletableFuture<>();
        
        try {
            LLMService service = getLLMService();
            
            StringBuilder response = new StringBuilder();
            
            LLMService.RequestConfig config = new LLMService.RequestConfig(
                llmFactory.getSelectedModel(service.getProvider())
            ).temperature(0.3)
             .maxTokens(4000)
             .stream(true);
            
            service.generateStream(
                prompt,
                config,
                chunk -> {
                    if (!controller.shouldStop()) {
                        response.append(chunk);
                    }
                },
                () -> {
                    if (!controller.shouldStop()) {
                        future.complete(response.toString());
                    } else {
                        future.completeExceptionally(new RuntimeException("Stopped by user"));
                    }
                },
                error -> future.completeExceptionally(new RuntimeException(error))
            );
        } catch (Exception e) {
            future.completeExceptionally(e);
        }
        
        return future;
    }
}