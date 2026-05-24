package com.kuai.project.ai.deepseek;

import com.intellij.openapi.project.Project;
import com.kuai.project.ai.services.ConversationManager;
import com.kuai.project.ai.services.llm.LLMService;
import com.kuai.project.ai.services.llm.LLMServiceFactory;

import java.util.List;
import java.util.function.Consumer;

/**
 * Intelligent summarizer for DeepSeek sessions
 * Generates structured summaries of development conversations
 */
public class DeepSeekSummarizer {
    
    private final Project project;
    private final LLMService llmService;
    private final ConversationManager conversationManager;
    
    public enum SummaryType {
        MODULE_SUMMARY("Module Summary"),
        TECHNICAL_DECISIONS("Technical Decisions"),
        CODE_FILES("Code Files Created"),
        NEXT_STEPS("Next Steps"),
        FULL_PROJECT("Full Project Status");
        
        private final String displayName;
        
        SummaryType(String displayName) {
            this.displayName = displayName;
        }
        
        public String getDisplayName() {
            return displayName;
        }
    }
    
    public DeepSeekSummarizer(Project project) {
        this.project = project;
        LLMServiceFactory factory = new LLMServiceFactory(project);
        this.llmService = factory.getCurrentService();
        this.conversationManager = new ConversationManager(project);
    }
    
    /**
     * Generate a comprehensive module summary
     */
    public void generateModuleSummary(
            String moduleName,
            List<ConversationManager.Message> messages,
            Consumer<String> onComplete,
            Consumer<String> onError) {
        
        String prompt = buildModuleSummaryPrompt(moduleName, messages);
        
        llmService.generate(
            prompt,
            new LLMService.RequestConfig(llmService.getDefaultModel())
                .temperature(0.3)
                .maxTokens(1500)
                .systemPrompt("You are a technical documentation expert. Generate clear, concise summaries."),
            onComplete,
            onError
        );
    }
    
    /**
     * Extract technical decisions from conversation
     */
    public void extractTechnicalDecisions(
            List<ConversationManager.Message> messages,
            Consumer<List<DeepSeekDecision>> onComplete,
            Consumer<String> onError) {
        
        String prompt = buildDecisionExtractionPrompt(messages);
        
        llmService.generate(
            prompt,
            new LLMService.RequestConfig(llmService.getDefaultModel())
                .temperature(0.2)
                .maxTokens(1000)
                .systemPrompt("You are a software architect. Identify and document technical decisions."),
            response -> {
                // Parse decisions from response
                List<DeepSeekDecision> decisions = parseDecisionsFromResponse(response);
                onComplete.accept(decisions);
            },
            onError
        );
    }
    
    /**
     * Generate a high-level project status report
     */
    public void generateProjectStatus(
            List<DeepSeekModule> modules,
            Consumer<String> onComplete,
            Consumer<String> onError) {
        
        StringBuilder prompt = new StringBuilder();
        prompt.append("Generate a high-level project status report based on these modules:\n\n");
        
        for (DeepSeekModule module : modules) {
            prompt.append("## Module: ").append(module.getName()).append("\n");
            prompt.append("- Messages: ").append(module.getMessageCount()).append("\n");
            prompt.append("- Status: ").append(module.getStatus()).append("\n");
            if (module.getSummary() != null && !module.getSummary().isEmpty()) {
                prompt.append("- Summary: ").append(module.getSummary()).append("\n");
            }
            prompt.append("\n");
        }
        
        prompt.append("\nProvide a concise project status report including:\n");
        prompt.append("1. Overall progress\n");
        prompt.append("2. Completed modules\n");
        prompt.append("3. Current focus\n");
        prompt.append("4. Next steps\n");
        
        llmService.generate(
            prompt.toString(),
            new LLMService.RequestConfig(llmService.getDefaultModel())
                .temperature(0.3)
                .maxTokens(1000),
            onComplete,
            onError
        );
    }
    
    /**
     * Build prompt for module summary
     */
    private String buildModuleSummaryPrompt(String moduleName, List<ConversationManager.Message> messages) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("Please generate a comprehensive summary for the development module: '")
              .append(moduleName).append("'\n\n");
        
        prompt.append("Format the summary with these sections:\n\n");
        prompt.append("## 📋 Overview\n");
        prompt.append("What was this module about? What were the main goals?\n\n");
        prompt.append("## ✅ Accomplishments\n");
        prompt.append("- List key features implemented\n");
        prompt.append("- List important code files created\n");
        prompt.append("- Note any significant progress\n\n");
        prompt.append("## 🔑 Technical Decisions\n");
        prompt.append("- Important architectural choices\n");
        prompt.append("- Design patterns used\n");
        prompt.append("- Technology selections\n\n");
        prompt.append("## 🐛 Issues & Solutions\n");
        prompt.append("- Problems encountered and how they were solved\n");
        prompt.append("- Current known issues (if any)\n\n");
        prompt.append("## 🚀 Next Steps\n");
        prompt.append("- What should be done next?\n");
        prompt.append("- Pending tasks\n\n");
        prompt.append("## 📝 Notes\n");
        prompt.append("- Any other important information\n\n");
        
        prompt.append("Here is the conversation history:\n\n");
        
        int count = 0;
        for (ConversationManager.Message msg : messages) {
            if (count++ > 100) break; // Limit to last 100 messages
            
            String role = msg.getRole();
            String content = msg.getContent();
            
            // Truncate very long messages
            if (content.length() > 500) {
                content = content.substring(0, 500) + "... [truncated]";
            }
            
            prompt.append("### ").append(role).append("\n");
            prompt.append(content).append("\n\n");
        }
        
        return prompt.toString();
    }
    
    /**
     * Build prompt for extracting technical decisions
     */
    private String buildDecisionExtractionPrompt(List<ConversationManager.Message> messages) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("Extract all technical decisions made in this conversation. ");
        prompt.append("A technical decision is any choice that affects architecture, ");
        prompt.append("technology selection, design patterns, or implementation approach.\n\n");
        
        prompt.append("For each decision, provide:\n");
        prompt.append("- Title: Brief description\n");
        prompt.append("- Decision: What was decided\n");
        prompt.append("- Alternatives: Other options considered (if mentioned)\n");
        prompt.append("- Rationale: Why this choice was made\n");
        prompt.append("- Consequences: Implications of this decision\n\n");
        
        prompt.append("Format as JSON array with fields: title, decision, alternatives, rationale, consequences\n\n");
        prompt.append("Conversation:\n\n");
        
        for (ConversationManager.Message msg : messages) {
            prompt.append(msg.getRole()).append(": ").append(msg.getContent()).append("\n\n");
        }
        
        return prompt.toString();
    }
    
    /**
     * Parse decisions from LLM response
     */
    private List<DeepSeekDecision> parseDecisionsFromResponse(String response) {
        List<DeepSeekDecision> decisions = new java.util.ArrayList<>();
        
        // Try to extract JSON if present
        try {
            int startIdx = response.indexOf('[');
            int endIdx = response.lastIndexOf(']');
            
            if (startIdx >= 0 && endIdx > startIdx) {
                String jsonStr = response.substring(startIdx, endIdx + 1);
                com.google.gson.Gson gson = new com.google.gson.Gson();
                com.google.gson.reflect.TypeToken<List<DeepSeekDecision>> typeToken = 
                    new com.google.gson.reflect.TypeToken<List<DeepSeekDecision>>() {};
                List<DeepSeekDecision> parsed = gson.fromJson(jsonStr, typeToken.getType());
                if (parsed != null) {
                    return parsed;
                }
            }
        } catch (Exception e) {
            // JSON parsing failed, fall back to text parsing
        }
        
        // Fallback: parse as text
        String[] sections = response.split("(?=Title:|Decision:)");
        for (String section : sections) {
            if (section.trim().isEmpty()) continue;
            
            DeepSeekDecision decision = new DeepSeekDecision();
            
            // Simple text parsing
            if (section.contains("Title:")) {
                decision.setTitle(extractField(section, "Title:", "\n"));
            }
            if (section.contains("Decision:")) {
                decision.setDecision(extractField(section, "Decision:", "\n"));
            }
            if (section.contains("Rationale:")) {
                decision.setRationale(extractField(section, "Rationale:", "\n"));
            }
            
            if (decision.getTitle() != null || decision.getDecision() != null) {
                decisions.add(decision);
            }
        }
        
        return decisions;
    }
    
    /**
     * Extract field from text
     */
    private String extractField(String text, String prefix, String delimiter) {
        int startIdx = text.indexOf(prefix);
        if (startIdx < 0) return null;
        
        startIdx += prefix.length();
        int endIdx = text.indexOf(delimiter, startIdx);
        if (endIdx < 0) endIdx = text.length();
        
        return text.substring(startIdx, endIdx).trim();
    }
    
    /**
     * Generate a concise one-paragraph summary (for tooltips)
     */
    public String generateQuickSummary(String conversation) {
        if (conversation == null || conversation.isEmpty()) {
            return "No conversation yet.";
        }
        
        // Simple heuristic: take first user message and first assistant response
        String[] lines = conversation.split("\n");
        StringBuilder quick = new StringBuilder();
        
        boolean foundUser = false;
        boolean foundAssistant = false;
        
        for (String line : lines) {
            if (!foundUser && line.startsWith("[User]:")) {
                quick.append("User asked: ").append(line.substring(7).trim());
                foundUser = true;
            } else if (!foundAssistant && line.startsWith("[Assistant]:")) {
                String response = line.substring(11).trim();
                if (response.length() > 100) {
                    response = response.substring(0, 97) + "...";
                }
                quick.append("\nAI responded: ").append(response);
                foundAssistant = true;
                break;
            }
        }
        
        return quick.length() > 0 ? quick.toString() : "Conversation in progress...";
    }
}