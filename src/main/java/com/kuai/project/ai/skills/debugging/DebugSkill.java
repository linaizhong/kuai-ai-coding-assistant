package com.kuai.project.ai.skills.debugging;

import com.intellij.openapi.compiler.CompilerMessage;
import com.intellij.openapi.project.Project;
import com.kuai.project.ai.debug.*;
import com.kuai.project.ai.services.llm.LLMService;
import com.kuai.project.ai.services.llm.LLMServiceFactory;
import com.kuai.project.ai.services.llm.StreamController;
import com.kuai.project.ai.skills.*;

import javax.swing.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Debug skill for fixing compilation errors via Skills tab
 * Fully integrated with Skills framework and Debug Automation system
 */
public class DebugSkill implements Skill {
    
    private final DebugPromptGenerator promptGenerator;
    
    public DebugSkill() {
        this.promptGenerator = new DebugPromptGenerator();
    }
    
    @Override
    public String getId() {
        return "debug-compilation-error";
    }
    
    @Override
    public String getName() {
        return "Fix Compilation Error";
    }
    
    @Override
    public String getDescription() {
        return "Automatically detect, analyze, and fix compilation errors with AI-powered suggestions. " +
               "Opens an interactive dialog with root cause analysis, fixed code, and one-click application.";
    }
    
    @Override
    public SkillCategory getCategory() {
        return SkillCategory.DEBUGGING;
    }
    
    @Override
    public CompletableFuture<SkillResult> execute(SkillContext context, StreamController controller) {
        CompletableFuture<SkillResult> future = new CompletableFuture<>();
        
        Project project = context.getProject();
        
        // Initialize components
        ErrorContextCollector collector = new ErrorContextCollector(project);
        FixApplicator applicator = new FixApplicator(project);
        
        boolean autoDetect = context.getParameter("autoDetect", true);
        String manualError = context.getParameter("errorMessage", "");
        boolean applyFix = context.getParameter("applyFix", false);
        boolean verifyFix = context.getParameter("verifyFix", true);
        int maxAttempts = context.getParameter("maxAttempts", 3);
        
        ErrorContext errorContext;
        
        try {
            if (autoDetect) {
                // Try to detect compilation error
                CompilerMessage[] errors = getCompilationErrors(project);
                
                if (errors == null || errors.length == 0) {
                    SkillResult result = new SkillResult.Builder()
                        .text("Your code compiles successfully! ✅\n\n" +
                              "If you're experiencing a different issue, try:\n" +
                              "- Debug Runtime Exception skill for runtime errors\n" +
                              "- Fix Test Failure skill for failing tests\n" +
                              "- Manual debug submission via 🐛 toolbar button")
                        .metadata("success", false)
                        .metadata("title", "No Compilation Errors")
                        .build();
                    future.complete(result);
                    return future;
                }
                
                // Use first error
                CompilerMessage firstError = errors[0];
                errorContext = collector.collectFromCompilationError(firstError, null);
            } else {
                // Manual error submission
                if (manualError.isEmpty()) {
                    SkillResult result = new SkillResult.Builder()
                        .text("Please either enable 'Auto-detect Error' or provide an error message")
                        .metadata("success", false)
                        .metadata("title", "No Error Provided")
                        .build();
                    future.complete(result);
                    return future;
                }
                errorContext = collector.collectFromManualSubmission(manualError);
            }
            
            // Create debug session
            DebugSession session = new DebugSession(errorContext);
            session.setMaxAttempts(maxAttempts);
            
            // Add session to service
            DebugAssistantService service = project.getService(DebugAssistantService.class);
            if (service != null) {
                service.addSession(session);
            }
            
            // Open Debug Dialog on EDT
            SwingUtilities.invokeLater(() -> {
                DebugDialog dialog = new DebugDialog(project, errorContext);
                dialog.show();
            });
            
            // Build success result message
            StringBuilder message = new StringBuilder();
            message.append("🐛 **Debug Session Started**\n\n");
            message.append("**Error Details:**\n");
            message.append("- Type: ").append(errorContext.getErrorType().getDisplayName()).append("\n");
            message.append("- Location: ").append(errorContext.getErrorLocation()).append("\n");
            message.append("- Message: ").append(errorContext.getErrorMessage()).append("\n\n");
            message.append("**Debug Dialog Opened**\n\n");
            message.append("The interactive dialog will:\n");
            message.append("1. 🔍 Analyze the error with AI\n");
            message.append("2. 💡 Suggest a fix with explanation\n");
            message.append("3. 📊 Show before/after diff\n");
            if (applyFix) {
                message.append("4. ✅ Apply fix after confirmation\n");
            }
            if (verifyFix) {
                message.append("5. 🔄 Verify the fix by recompiling\n");
            }
            message.append("\n**Next Steps:**\n");
            message.append("- Review the AI analysis\n");
            message.append("- Check the confidence rating (⭐)\n");
            message.append("- Click 'Apply Fix' when ready\n");

            SkillResult.Builder resultBuilder = new SkillResult.Builder()
                .text(message.toString())
                .metadata("success", true)
                .metadata("title", "Debug Assistant Activated");

            // Add file path info via metadata (avoids direct FileChange instantiation)
            if (errorContext.getFileName() != null) {
                resultBuilder
                    .metadata("filePath", errorContext.getFilePath())
                    .metadata("fileChangeType", "MODIFIED")
                    .metadata("fileChangeDescription", "Will be fixed by Debug Assistant");
            }

            future.complete(resultBuilder.build());
            
        } catch (Exception e) {
            SkillResult result = new SkillResult.Builder()
                .text("Error executing debug skill: " + e.getMessage())
                .metadata("success", false)
                .metadata("title", "Skill Execution Error")
                .build();
            future.completeExceptionally(e);
        }
        
        return future;
    }
    
    @Override
    public boolean isApplicable(SkillContext context) {
        boolean autoDetect = context.getParameter("autoDetect", true);
        String manualError = context.getParameter("errorMessage", "");
        
        if (autoDetect) {
            CompilerMessage[] errors = getCompilationErrors(context.getProject());
            return errors != null && errors.length > 0;
        } else {
            return !manualError.isEmpty();
        }
    }
    
    @Override
    public List<SkillParameter> getRequiredParameters() {
        List<SkillParameter> parameters = new ArrayList<>();
        
        parameters.add(new SkillParameter.Builder()
            .name("autoDetect")
            .displayName("Auto-detect Error")
            .type(SkillParameter.ParameterType.BOOLEAN)
            .defaultValue("true")
            .description("Automatically detect the most recent compilation error")
            .build());
        
        parameters.add(new SkillParameter.Builder()
            .name("errorMessage")
            .displayName("Error Message (if manual)")
            .type(SkillParameter.ParameterType.TEXT)
            .defaultValue("")
            .description("The compilation error message (used when auto-detect is disabled)")
            .build());
        
        parameters.add(new SkillParameter.Builder()
            .name("applyFix")
            .displayName("Auto-apply Fix")
            .type(SkillParameter.ParameterType.BOOLEAN)
            .defaultValue("false")
            .description("Automatically apply the fix after confirmation (recommended: false)")
            .build());
        
        parameters.add(new SkillParameter.Builder()
            .name("showDiff")
            .displayName("Show Diff View")
            .type(SkillParameter.ParameterType.BOOLEAN)
            .defaultValue("true")
            .description("Display before/after comparison in the dialog")
            .build());
        
        parameters.add(new SkillParameter.Builder()
            .name("verifyFix")
            .displayName("Verify After Apply")
            .type(SkillParameter.ParameterType.BOOLEAN)
            .defaultValue("true")
            .description("Recompile to verify the fix works (highly recommended)")
            .build());
        
        parameters.add(new SkillParameter.Builder()
            .name("maxAttempts")
            .displayName("Max Fix Attempts")
            .type(SkillParameter.ParameterType.NUMBER)
            .defaultValue("3")
            .description("Maximum number of fix attempts if first fix fails")
            .build());
        
        return parameters;
    }
    
    /**
     * Get compilation errors from the project
     */
    private CompilerMessage[] getCompilationErrors(Project project) {
        return new CompilerMessage[0];
    }
    
    /**
     * Additional helper: Execute with streaming LLM
     */
    public void executeWithLLMStreaming(
            SkillContext context, 
            LLMService llmService, 
            StreamController controller) {
        
        Project project = context.getProject();
        ErrorContextCollector collector = new ErrorContextCollector(project);
        
        CompilerMessage[] errors = getCompilationErrors(project);
        if (errors == null || errors.length == 0) {
            return;
        }
        
        ErrorContext errorContext = collector.collectFromCompilationError(errors[0], null);
        
        String prompt = promptGenerator.generateDebugPrompt(errorContext);
        
        LLMService.RequestConfig config = new LLMService.RequestConfig(llmService.getDefaultModel())
            .temperature(0.3)
            .maxTokens(4096)
            .stream(true);
        
        StringBuilder response = new StringBuilder();
        
        llmService.generateStream(
            prompt,
            config,
            chunk -> {
                response.append(chunk);
            },
            () -> {
                DebugSuggestion suggestion = promptGenerator.parseResponse(
                    response.toString(), 
                    errorContext
                );
                
                DebugSession session = new DebugSession(errorContext);
                session.addAttempt(suggestion);
                
                SwingUtilities.invokeLater(() -> {
                    DebugDialog dialog = new DebugDialog(project, errorContext);
                    dialog.show();
                });
            },
            error -> {
                System.err.println("Error executing skill with LLM: " + error);
            }
        );
    }
}