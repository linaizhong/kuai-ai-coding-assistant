package com.kuai.project.ai.deepseek;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.openapi.vfs.VirtualFileManager;
import com.kuai.project.ai.services.ConversationManager;
import com.kuai.project.ai.services.llm.LLMService;

import java.io.*;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Core manager for DeepSeek project sessions
 * Handles module creation, storage, summarization, and token tracking
 */
public class DeepSeekSessionManager {
    
    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .serializeNulls()
            .create();
    
    private final Project project;
    private final String storagePath;
    private final Map<String, DeepSeekModule> modules;
    private final Map<String, List<DeepSeekDecision>> decisions;
    
    private DeepSeekModule currentModule;
    private final ConversationManager conversationManager;
    private final LLMService llmService;
    
    // Token estimation (rough: 1 token ≈ 4 chars)
    private static final int CHARS_PER_TOKEN = 4;
    
    public DeepSeekSessionManager(Project project) {
        this.project = project;
        this.conversationManager = new ConversationManager(project);
        
        // Get LLM service (use current provider)
        com.kuai.project.ai.services.llm.LLMServiceFactory factory = 
            new com.kuai.project.ai.services.llm.LLMServiceFactory(project);
        this.llmService = factory.getCurrentService();
        
        // Set up storage
        String basePath = project.getBasePath();
        this.storagePath = basePath != null 
            ? basePath + File.separator + DeepSeekConstants.DEEPSEEK_DIR 
            : DeepSeekConstants.DEEPSEEK_DIR;
        
        this.modules = new ConcurrentHashMap<>();
        this.decisions = new ConcurrentHashMap<>();
        
        // Create storage directories
        createStorageDirectories();
        
        // Load existing sessions
        loadAllModules();
    }
    
    /**
     * Create necessary storage directories
     */
    private void createStorageDirectories() {
        try {
            Paths.get(storagePath, DeepSeekConstants.SESSIONS_DIR).toFile().mkdirs();
            Paths.get(storagePath, DeepSeekConstants.SUMMARIES_DIR).toFile().mkdirs();
            Paths.get(storagePath, DeepSeekConstants.DECISIONS_DIR).toFile().mkdirs();
        } catch (Exception e) {
            System.err.println("Failed to create DeepSeek storage directories: " + e.getMessage());
        }
    }
    
    /**
     * Load all existing modules from disk
     */
    private void loadAllModules() {
        File sessionsDir = Paths.get(storagePath, DeepSeekConstants.SESSIONS_DIR).toFile();
        if (!sessionsDir.exists()) return;
        
        File[] sessionFiles = sessionsDir.listFiles((dir, name) -> name.endsWith(".json"));
        if (sessionFiles == null) return;
        
        for (File file : sessionFiles) {
            try {
                String content = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
                DeepSeekModule module = GSON.fromJson(content, DeepSeekModule.class);
                if (module != null && module.getId() != null) {
                    modules.put(module.getId(), module);
                    
                    // Load decisions for this module
                    loadDecisionsForModule(module.getId());
                }
            } catch (Exception e) {
                System.err.println("Failed to load module from " + file.getName() + ": " + e.getMessage());
            }
        }
    }
    
    /**
     * Load decisions for a specific module
     */
    private void loadDecisionsForModule(String moduleId) {
        File decisionFile = Paths.get(storagePath, DeepSeekConstants.DECISIONS_DIR, moduleId + ".json").toFile();
        if (!decisionFile.exists()) return;
        
        try {
            String content = new String(Files.readAllBytes(decisionFile.toPath()), StandardCharsets.UTF_8);
            Type listType = new TypeToken<List<DeepSeekDecision>>(){}.getType();
            List<DeepSeekDecision> moduleDecisions = GSON.fromJson(content, listType);
            if (moduleDecisions != null) {
                decisions.put(moduleId, moduleDecisions);
            }
        } catch (Exception e) {
            System.err.println("Failed to load decisions for module " + moduleId + ": " + e.getMessage());
        }
    }
    
    /**
     * Create a new module
     */
    public DeepSeekModule createModule(String name, String description) {
        DeepSeekModule module = new DeepSeekModule(name, description);
        modules.put(module.getId(), module);
        decisions.put(module.getId(), new ArrayList<>());
        
        // Save immediately
        saveModule(module);
        
        return module;
    }
    
    /**
     * Save module to disk
     */
    public void saveModule(DeepSeekModule module) {
        try {
            Path filePath = Paths.get(storagePath, DeepSeekConstants.SESSIONS_DIR, module.getId() + ".json");
            String json = GSON.toJson(module);
            Files.write(filePath, json.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            System.err.println("Failed to save module " + module.getName() + ": " + e.getMessage());
        }
    }
    
    /**
     * Switch to a different module
     */
    public void switchToModule(String moduleId) {
        DeepSeekModule module = modules.get(moduleId);
        if (module != null) {
            // Update last active time
            module.setLastActiveAt(System.currentTimeMillis());
            currentModule = module;
            saveModule(module);
        }
    }
    
    /**
     * Get current module
     */
    public DeepSeekModule getCurrentModule() {
        if (currentModule == null && !modules.isEmpty()) {
            // Find most recently active module
            currentModule = modules.values().stream()
                .max(Comparator.comparingLong(DeepSeekModule::getLastActiveAt))
                .orElse(null);
        }
        return currentModule;
    }
    
    /**
     * Estimate tokens in a text
     */
    public int estimateTokens(String text) {
        if (text == null) return 0;
        return text.length() / CHARS_PER_TOKEN;
    }
    
    /**
     * Update token count for current module
     */
    public void updateTokenCount(String newContent) {
        if (currentModule == null) return;
        
        int tokens = estimateTokens(newContent);
        currentModule.addEstimatedTokens(tokens);
        currentModule.incrementMessageCount();
        currentModule.setLastActiveAt(System.currentTimeMillis());
        
        saveModule(currentModule);
        
        // Check if we need to warn about token limit
        checkTokenLimit();
    }
    
    /**
     * Check if approaching token limit and notify if needed
     */
    private void checkTokenLimit() {
        if (currentModule == null) return;
        
        int currentTokens = currentModule.getEstimatedTokens();
        
        if (currentTokens >= DeepSeekConstants.AUTO_SUMMARY_THRESHOLD) {
            // Auto-summary threshold reached
            DeepSeekNotifications.notifyTokenLimitApproaching(
                project,
                currentModule.getName(),
                currentTokens,
                DeepSeekConstants.MAX_TOKENS,
                () -> generateSummary(currentModule.getId()),
                () -> {} // Switch module handled separately
            );
        } else if (currentTokens >= DeepSeekConstants.WARNING_THRESHOLD) {
            // Warning threshold reached
            DeepSeekNotifications.notifyTokenLimitApproaching(
                project,
                currentModule.getName(),
                currentTokens,
                DeepSeekConstants.MAX_TOKENS,
                () -> generateSummary(currentModule.getId()),
                () -> {} // Switch module handled separately
            );
        }
    }
    
    /**
     * Generate summary for a module using LLM
     */
//    public void generateSummary(String moduleId) {
//        DeepSeekModule module = modules.get(moduleId);
//        if (module == null) return;
//
//        // Get conversation history
//        List<ConversationManager.Message> messages = conversationManager.buildContextMessages(
//            DeepSeekConstants.SUMMARY_MESSAGE_COUNT,
//            DeepSeekConstants.MAX_TOKENS / 2
//        );
//
//        if (messages.isEmpty()) {
//            return;
//        }
//
//        // Build summary prompt
//        StringBuilder prompt = new StringBuilder();
//        prompt.append("Please generate a concise summary of the following development conversation.\n\n");
//        prompt.append("Focus on:\n");
//        prompt.append("1. What was accomplished\n");
//        prompt.append("2. Key technical decisions made\n");
//        prompt.append("3. Any pending issues or next steps\n");
//        prompt.append("4. Important code files created or modified\n\n");
//        prompt.append("Conversation:\n\n");
//
//        for (ConversationManager.Message msg : messages) {
//            prompt.append("[").append(msg.getRole()).append("]: ").append(msg.getContent()).append("\n\n");
//        }
//
//        // Use LLM to generate summary (async)
//        llmService.generateStream(
//            prompt.toString(),
//            new LLMService.RequestConfig(llmService.getDefaultModel())
//                .temperature(0.3)
//                .maxTokens(1000)
//                .stream(false),
//            summary -> {
//                // Save summary
//                module.setSummary(summary);
//                saveModule(module);
//
//                // Also save to separate summary file
//                saveSummaryToFile(module, summary);
//
//                // Notify user
//                DeepSeekNotifications.notifySummaryGenerated(
//                    project,
//                    module.getName(),
//                    getSummaryPath(module)
//                );
//            },
//            error -> {
//                System.err.println("Failed to generate summary: " + error);
//            }
//        );
//    }
    /**
     * Generate summary for a module using LLM
     */
    public void generateSummary(String moduleId) {
        DeepSeekModule module = modules.get(moduleId);
        if (module == null) return;

        // Get conversation history
        List<ConversationManager.Message> messages = conversationManager.buildContextMessages(
                DeepSeekConstants.SUMMARY_MESSAGE_COUNT,
                DeepSeekConstants.MAX_TOKENS / 2
        );

        if (messages.isEmpty()) {
            return;
        }

        // Build summary prompt
        StringBuilder prompt = new StringBuilder();
        prompt.append("Please generate a concise summary of the following development conversation.\n\n");
        prompt.append("Focus on:\n");
        prompt.append("1. What was accomplished\n");
        prompt.append("2. Key technical decisions made\n");
        prompt.append("3. Any pending issues or next steps\n");
        prompt.append("4. Important code files created or modified\n\n");
        prompt.append("Conversation:\n\n");

        for (ConversationManager.Message msg : messages) {
            prompt.append("[").append(msg.getRole()).append("]: ").append(msg.getContent()).append("\n\n");
        }

        // FIXED: Use non-streaming version to match parameter count
        llmService.generate(
                prompt.toString(),
                new LLMService.RequestConfig(llmService.getDefaultModel())
                        .temperature(0.3)
                        .maxTokens(1000),
                summary -> {
                    // Save summary
                    module.setSummary(summary);
                    saveModule(module);

                    // Also save to separate summary file
                    saveSummaryToFile(module, summary);

                    // Notify user
                    DeepSeekNotifications.notifySummaryGenerated(
                            project,
                            module.getName(),
                            getSummaryPath(module)
                    );
                },
                error -> {
                    System.err.println("Failed to generate summary: " + error);
                }
        );
    }

    /**
     * Save summary to separate markdown file
     */
    private void saveSummaryToFile(DeepSeekModule module, String summary) {
        try {
            String filename = module.getId() + "_" + 
                module.getName().replaceAll("[^a-zA-Z0-9]", "_") + ".md";
            Path filePath = Paths.get(storagePath, DeepSeekConstants.SUMMARIES_DIR, filename);
            
            StringBuilder content = new StringBuilder();
            content.append("# Module Summary: ").append(module.getName()).append("\n\n");
            content.append("**Generated:** ").append(new Date()).append("\n\n");
            content.append("**Status:** ").append(module.getStatus()).append("\n\n");
            content.append("**Messages:** ").append(module.getMessageCount()).append("\n\n");
            content.append("**Estimated Tokens:** ").append(module.getEstimatedTokens()).append("\n\n");
            content.append("---\n\n");
            content.append(summary);
            
            Files.write(filePath, content.toString().getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            System.err.println("Failed to save summary file: " + e.getMessage());
        }
    }
    
    /**
     * Get path to summary file
     */
    private String getSummaryPath(DeepSeekModule module) {
        return Paths.get(storagePath, DeepSeekConstants.SUMMARIES_DIR, 
            module.getId() + "_" + module.getName().replaceAll("[^a-zA-Z0-9]", "_") + ".md")
            .toString();
    }
    
    /**
     * Record a technical decision
     */
    public void recordDecision(DeepSeekDecision decision) {
        if (decision.getModuleId() == null && currentModule != null) {
            decision.setModuleId(currentModule.getId());
        }
        
        String moduleId = decision.getModuleId();
        if (moduleId == null) return;
        
        List<DeepSeekDecision> moduleDecisions = decisions.computeIfAbsent(
            moduleId, k -> new ArrayList<>()
        );
        moduleDecisions.add(decision);
        
        // Save decisions to disk
        saveDecisions(moduleId);
        
        // Notify user
        DeepSeekNotifications.notifyDecisionRecorded(project, decision.getTitle());
    }
    
    /**
     * Save decisions for a module
     */
    private void saveDecisions(String moduleId) {
        List<DeepSeekDecision> moduleDecisions = decisions.get(moduleId);
        if (moduleDecisions == null) return;
        
        try {
            Path filePath = Paths.get(storagePath, DeepSeekConstants.DECISIONS_DIR, moduleId + ".json");
            String json = GSON.toJson(moduleDecisions);
            Files.write(filePath, json.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            System.err.println("Failed to save decisions for module " + moduleId + ": " + e.getMessage());
        }
    }
    
    /**
     * Get all decisions for a module
     */
    public List<DeepSeekDecision> getDecisions(String moduleId) {
        return decisions.getOrDefault(moduleId, new ArrayList<>());
    }
    
    /**
     * Get all modules
     */
    public List<DeepSeekModule> getAllModules() {
        return new ArrayList<>(modules.values());
    }
    
    /**
     * Get active modules (not archived/completed)
     */
    public List<DeepSeekModule> getActiveModules() {
        return modules.values().stream()
            .filter(m -> m.getStatus() == DeepSeekModule.ModuleStatus.ACTIVE)
            .sorted(Comparator.comparingLong(DeepSeekModule::getLastActiveAt).reversed())
            .collect(Collectors.toList());
    }
    
    /**
     * Delete a module
     */
    public boolean deleteModule(String moduleId) {
        DeepSeekModule module = modules.remove(moduleId);
        if (module == null) return false;
        
        // Delete session file
        try {
            Path sessionFile = Paths.get(storagePath, DeepSeekConstants.SESSIONS_DIR, moduleId + ".json");
            Files.deleteIfExists(sessionFile);
            
            // Delete summary file
            Path summaryDir = Paths.get(storagePath, DeepSeekConstants.SUMMARIES_DIR);
            Files.list(summaryDir)
                .filter(p -> p.getFileName().toString().startsWith(moduleId))
                .forEach(p -> {
                    try { Files.deleteIfExists(p); } catch (IOException ignored) {}
                });
            
            // Delete decisions file
            Path decisionFile = Paths.get(storagePath, DeepSeekConstants.DECISIONS_DIR, moduleId + ".json");
            Files.deleteIfExists(decisionFile);
            decisions.remove(moduleId);
            
        } catch (IOException e) {
            System.err.println("Failed to delete module files: " + e.getMessage());
        }
        
        if (currentModule != null && currentModule.getId().equals(moduleId)) {
            currentModule = null;
        }
        
        return true;
    }
    
    /**
     * Get project summary (all modules)
     */
    public String getProjectSummary() {
        StringBuilder summary = new StringBuilder();
        summary.append("# DeepSeek Project Summary\n\n");
        summary.append("**Generated:** ").append(new Date()).append("\n\n");
        
        summary.append("## Modules\n\n");
        for (DeepSeekModule module : getAllModules()) {
            summary.append("### ").append(module.getName()).append("\n");
            summary.append("- Status: ").append(module.getStatus()).append("\n");
            summary.append("- Messages: ").append(module.getMessageCount()).append("\n");
            summary.append("- Tokens: ").append(module.getEstimatedTokens()).append("\n");
            summary.append("- Last active: ").append(module.getFormattedLastActive()).append("\n");
            
            List<DeepSeekDecision> moduleDecisions = getDecisions(module.getId());
            if (!moduleDecisions.isEmpty()) {
                summary.append("- Decisions: ").append(moduleDecisions.size()).append("\n");
            }
            
            if (module.getSummary() != null && !module.getSummary().isEmpty()) {
                summary.append("\n**Summary:**\n").append(module.getSummary()).append("\n");
            }
            summary.append("\n");
        }
        
        return summary.toString();
    }
    
    /**
     * Save project summary to file
     */
    public void saveProjectSummary() {
        try {
            Path filePath = Paths.get(storagePath, DeepSeekConstants.PROJECT_SUMMARY_FILE);
            String summary = getProjectSummary();
            Files.write(filePath, summary.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            System.err.println("Failed to save project summary: " + e.getMessage());
        }
    }
}