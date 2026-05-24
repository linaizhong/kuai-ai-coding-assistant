package com.kuai.project.ai.skills.debugging;

import com.intellij.execution.ui.ConsoleViewContentType;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowManager;
import com.intellij.psi.*;
import com.intellij.psi.search.FilenameIndex;
import com.intellij.psi.search.GlobalSearchScope;
import com.kuai.project.ai.skills.*;
import com.kuai.project.ai.services.llm.StreamController;
import org.jetbrains.annotations.NotNull;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Universal Debugging Skill that can:
 * - Debug selected code in editor
 * - Analyze exception stack traces from console
 * - Suggest fixes for common errors
 * - Add debug logging
 * - Set breakpoint suggestions
 */
public class UniversalDebugSkill extends BaseSkill {
    
    private static final Logger LOG = Logger.getInstance(UniversalDebugSkill.class);
    
    // Common exception patterns
    private static final Pattern EXCEPTION_PATTERN = Pattern.compile(
        "(?i)(Exception|Error|StackOverflow|NullPointer|ArrayIndexOutOfBounds|" +
        "IllegalArgument|IllegalState|ClassNotFound|NoSuchMethod|" +
        "NumberFormat|Arithmetic|FileNotFound|IOException|SQLException)" +
        "(?:.*?)(?:at\\s+([\\w.$]+)\\.([\\w$]+)\\(([^:]+):(\\d+)\\))",
        Pattern.MULTILINE
    );
    
    private static final Pattern STACK_TRACE_LINE = Pattern.compile(
        "at\\s+([\\w.$]+)\\.([\\w$]+)\\(([^:]+):(\\d+)\\)",
        Pattern.MULTILINE
    );
    
    public UniversalDebugSkill(Project project) {
        super(project,
            "universal-debug",
            "Universal Debugger",
            "Debug code, analyze exceptions, and suggest fixes. Can read from editor or console output.",
            SkillCategory.DEBUGGING,
            "debug", "debugging", "exception", "error", "stacktrace", "console", "fix"
        );
    }
    
    @Override
    public List<SkillParameter> getRequiredParameters() {
        List<SkillParameter> params = new ArrayList<>();
        
        params.add(new SkillParameter.Builder()
            .name("debugTarget")
            .displayName("Debug Target")
            .type(SkillParameter.ParameterType.ENUM)
            .description("What would you like to debug?")
            .options(new String[]{
                "Auto-detect (smart detection)",
                "Selected Code in Editor",
                "Console Exception",
                "Whole Current File",
                "Add Debug Logging",
                "Suggest Breakpoints"
            })
            .defaultValue("Auto-detect (smart detection)")
            .required(true)
            .build());
        
        params.add(new SkillParameter.Builder()
            .name("errorDescription")
            .displayName("Error Description (Optional)")
            .type(SkillParameter.ParameterType.TEXT)
            .description("Describe the error you're seeing (if not from console)")
            .defaultValue("")
            .required(false)
            .build());
        
        params.add(new SkillParameter.Builder()
            .name("debugLevel")
            .displayName("Debug Depth")
            .type(SkillParameter.ParameterType.ENUM)
            .description("How deep should the analysis go?")
            .options(new String[]{
                "Quick Scan (surface issues)",
                "Detailed Analysis",
                "Comprehensive (with fix suggestions)"
            })
            .defaultValue("Detailed Analysis")
            .required(true)
            .build());
        
        params.add(new SkillParameter.Builder()
            .name("includeFix")
            .displayName("Suggest Fixes")
            .type(SkillParameter.ParameterType.BOOLEAN)
            .description("Include code fixes for identified issues")
            .defaultValue("true")
            .required(false)
            .build());
        
        params.add(new SkillParameter.Builder()
            .name("addLogging")
            .displayName("Add Debug Logging")
            .type(SkillParameter.ParameterType.BOOLEAN)
            .description("Add logging statements to help debug")
            .defaultValue("false")
            .required(false)
            .build());
        
        params.add(new SkillParameter.Builder()
            .name("specificLine")
            .displayName("Specific Line Number (Optional)")
            .type(SkillParameter.ParameterType.NUMBER)
            .description("Focus on a specific line number")
            .defaultValue("0")
            .required(false)
            .build());
        
        return params;
    }
    
    @Override
    public boolean isApplicable(SkillContext context) {
        // Always applicable - can work with or without selection
        return true;
    }
    
    @Override
    public CompletableFuture<SkillResult> execute(SkillContext context, StreamController controller) {
        String target = context.getParameter("debugTarget", "Auto-detect (smart detection)");
        String errorDesc = context.getParameter("errorDescription", "");
        String debugLevel = context.getParameter("debugLevel", "Detailed Analysis");
        boolean includeFix = context.getParameter("includeFix", true);
        boolean addLogging = context.getParameter("addLogging", false);
        int specificLine = context.getParameter("specificLine", 0);
        
        return CompletableFuture.supplyAsync(() -> {
            DebugContext debugContext = collectDebugInfo(context, target, errorDesc, specificLine);
            String prompt = buildDebugPrompt(debugContext, target, debugLevel, includeFix, addLogging);
            
            // Send to LLM for analysis
            String analysis = sendToLLMSync(prompt, controller);
            
            // Format the result
            return formatDebugResult(analysis, debugContext, includeFix);
        });
    }
    
    /**
     * Collect debug information from various sources
     */
    private DebugContext collectDebugInfo(SkillContext context, String target, 
                                          String errorDesc, int specificLine) {
        DebugContext debugContext = new DebugContext();
        debugContext.setErrorDescription(errorDesc);
        
        // Get editor and selected text
        Editor editor = context.getEditor();
        String selectedText = context.getSelectedText();
        PsiFile psiFile = context.getPsiFile();
        
        // Auto-detect mode
        if (target.equals("Auto-detect (smart detection)")) {
            // Check console first for exceptions
            String consoleText = getConsoleOutput();
            if (consoleText != null && !consoleText.isEmpty()) {
                List<StackTraceInfo> stacks = extractStackTraces(consoleText);
                if (!stacks.isEmpty()) {
                    debugContext.setStackTrace(stacks);
                    debugContext.setSource("console");
                    debugContext.setConsoleOutput(consoleText);
                }
            }
            
            // If no console exception, use selected text
            if (debugContext.getStackTrace().isEmpty() && selectedText != null && !selectedText.isEmpty()) {
                debugContext.setCodeSnippet(selectedText);
                debugContext.setSource("selection");
                if (psiFile != null) {
                    debugContext.setFileName(psiFile.getName());
                    debugContext.setLanguage(psiFile.getLanguage().getID());
                }
            }
            
            // If still nothing, use current file
            if (debugContext.isEmpty() && psiFile != null) {
                debugContext.setCodeSnippet(psiFile.getText());
                debugContext.setSource("file");
                debugContext.setFileName(psiFile.getName());
                debugContext.setLanguage(psiFile.getLanguage().getID());
            }
        } 
        // Specific modes
        else if (target.equals("Console Exception")) {
            String consoleText = getConsoleOutput();
            debugContext.setConsoleOutput(consoleText);
            debugContext.setStackTrace(extractStackTraces(consoleText));
            debugContext.setSource("console");
        }
        else if (target.equals("Selected Code in Editor")) {
            if (selectedText != null) {
                debugContext.setCodeSnippet(selectedText);
                debugContext.setSource("selection");
                if (psiFile != null) {
                    debugContext.setFileName(psiFile.getName());
                    debugContext.setLanguage(psiFile.getLanguage().getID());
                }
            }
        }
        else if (target.equals("Whole Current File")) {
            if (psiFile != null) {
                debugContext.setCodeSnippet(psiFile.getText());
                debugContext.setSource("file");
                debugContext.setFileName(psiFile.getName());
                debugContext.setLanguage(psiFile.getLanguage().getID());
            }
        }
        
        // Add specific line if provided
        if (specificLine > 0) {
            debugContext.setSpecificLine(specificLine);
            if (psiFile != null) {
                String lineContent = getLineContent(psiFile, specificLine);
                debugContext.setLineContent(lineContent);
            }
        }
        
        return debugContext;
    }
    
    /**
     * Get console output from running process
     */
    private String getConsoleOutput() {
        try {
            ToolWindow toolWindow = ToolWindowManager.getInstance(project)
                .getToolWindow("Run");
            if (toolWindow != null) {
                // This is a simplified version - actual console access may vary
                // You might need to use ConsoleViewImpl or other APIs
                return "[Console output would be captured here]";
            }
        } catch (Exception e) {
            LOG.warn("Could not access console", e);
        }
        return "";
    }
    
    /**
     * Extract stack traces from console text
     */
    private List<StackTraceInfo> extractStackTraces(String consoleText) {
        List<StackTraceInfo> stacks = new ArrayList<>();
        
        Matcher exceptionMatcher = EXCEPTION_PATTERN.matcher(consoleText);
        while (exceptionMatcher.find()) {
            StackTraceInfo info = new StackTraceInfo();
            info.setExceptionType(exceptionMatcher.group(1));
            
            // Find all stack trace lines
            Matcher lineMatcher = STACK_TRACE_LINE.matcher(consoleText);
            while (lineMatcher.find()) {
                StackFrame frame = new StackFrame(
                    lineMatcher.group(1),  // class name
                    lineMatcher.group(2),  // method name
                    lineMatcher.group(3),  // file name
                    Integer.parseInt(lineMatcher.group(4))  // line number
                );
                info.addFrame(frame);
            }
            
            stacks.add(info);
        }
        
        return stacks;
    }
    
    /**
     * Get specific line content from file
     */
    private String getLineContent(PsiFile file, int lineNumber) {
        try {
            String text = file.getText();
            String[] lines = text.split("\n");
            if (lineNumber > 0 && lineNumber <= lines.length) {
                return lines[lineNumber - 1].trim();
            }
        } catch (Exception e) {
            LOG.warn("Could not get line content", e);
        }
        return "";
    }
    
    /**
     * Build the debug prompt for LLM
     */
    private String buildDebugPrompt(DebugContext debugContext, String target,
                                     String debugLevel, boolean includeFix, boolean addLogging) {
        StringBuilder prompt = new StringBuilder();
        
        prompt.append("You are an expert debugger. Analyze the following and provide debugging assistance.\n\n");
        
        // Add context about what we're debugging
        prompt.append("=== DEBUG CONTEXT ===\n");
        prompt.append("Debug Target: ").append(target).append("\n");
        prompt.append("Debug Level: ").append(debugLevel).append("\n\n");
        
        // Add source information
        if (!debugContext.isEmpty()) {
            prompt.append("=== SOURCE ===\n");
            prompt.append("Source: ").append(debugContext.getSource()).append("\n");
            if (debugContext.getFileName() != null) {
                prompt.append("File: ").append(debugContext.getFileName()).append("\n");
            }
            if (debugContext.getLanguage() != null) {
                prompt.append("Language: ").append(debugContext.getLanguage()).append("\n");
            }
            prompt.append("\n");
        }
        
        // Add stack trace if available
        if (!debugContext.getStackTrace().isEmpty()) {
            prompt.append("=== STACK TRACE ===\n");
            for (StackTraceInfo stack : debugContext.getStackTrace()) {
                prompt.append("Exception: ").append(stack.getExceptionType()).append("\n");
                for (StackFrame frame : stack.getFrames()) {
                    prompt.append(String.format("  at %s.%s(%s:%d)\n",
                        frame.getClassName(),
                        frame.getMethodName(),
                        frame.getFileName(),
                        frame.getLineNumber()
                    ));
                }
                prompt.append("\n");
            }
        }
        
        // Add console output if available
        if (debugContext.getConsoleOutput() != null && !debugContext.getConsoleOutput().isEmpty()) {
            prompt.append("=== CONSOLE OUTPUT ===\n");
            prompt.append(debugContext.getConsoleOutput()).append("\n\n");
        }
        
        // Add code snippet
        if (debugContext.getCodeSnippet() != null && !debugContext.getCodeSnippet().isEmpty()) {
            prompt.append("=== CODE TO DEBUG ===\n");
            prompt.append("```").append(debugContext.getLanguage() != null ? 
                debugContext.getLanguage().toLowerCase() : "java").append("\n");
            prompt.append(debugContext.getCodeSnippet()).append("\n```\n\n");
        }
        
        // Add specific line focus
        if (debugContext.getSpecificLine() > 0) {
            prompt.append("=== FOCUS LINE ===\n");
            prompt.append("Line ").append(debugContext.getSpecificLine()).append(": ");
            prompt.append(debugContext.getLineContent()).append("\n\n");
        }
        
        // Add user's error description
        if (debugContext.getErrorDescription() != null && !debugContext.getErrorDescription().isEmpty()) {
            prompt.append("=== USER DESCRIPTION ===\n");
            prompt.append(debugContext.getErrorDescription()).append("\n\n");
        }
        
        // Request specific analysis
        prompt.append("=== ANALYSIS REQUEST ===\n");
        prompt.append("Please provide:\n");
        prompt.append("1. Root cause analysis of the issue\n");
        prompt.append("2. Where exactly the error occurs\n");
        prompt.append("3. Why it's happening\n");
        
        if (includeFix) {
            prompt.append("4. Code fix suggestions with explanations\n");
            prompt.append("5. Prevention strategies for the future\n");
        }
        
        if (addLogging) {
            prompt.append("6. Strategic logging points to add\n");
            prompt.append("7. What to log at each point\n");
        }
        
        prompt.append("\nBe specific about line numbers, variable states, and conditions.\n");
        
        return prompt.toString();
    }
    
    /**
     * Send prompt to LLM synchronously
     */
    private String sendToLLMSync(String prompt, StreamController controller) {
        try {
            CompletableFuture<String> future = executeLLM(prompt, controller);
            return future.join(); // Wait for completion
        } catch (Exception e) {
            LOG.error("LLM call failed", e);
            return "Error analyzing code: " + e.getMessage();
        }
    }
    
    /**
     * Format the debug analysis result
     */
    private SkillResult formatDebugResult(String analysis, DebugContext context, boolean includeFix) {
        StringBuilder result = new StringBuilder();
        
        result.append("🔍 **Universal Debug Analysis**\n\n");
        
        // Add summary header based on what was analyzed
        if (!context.getStackTrace().isEmpty()) {
            result.append("📋 **Exception Analysis**\n\n");
        } else if (context.getCodeSnippet() != null) {
            result.append("📝 **Code Analysis**\n\n");
        }
        
        // Add the analysis
        result.append(analysis).append("\n\n");
        
        // Add debugging tips
        result.append("💡 **Debugging Tips**\n");
        result.append("• Use breakpoints at the identified locations\n");
        result.append("• Check variable states before the error\n");
        result.append("• Consider edge cases and null values\n");
        
        if (includeFix) {
            result.append("\n• Apply the suggested fixes and retest\n");
            result.append("• Add unit tests to cover the edge case\n");
        }
        
        SkillResult.Builder builder = new SkillResult.Builder()
            .text(result.toString())
            .metadata("skill", "universal-debug")
            .metadata("hasStackTrace", !context.getStackTrace().isEmpty());
        
        // If we have a stack trace with file locations, create quick-fix suggestions
        if (!context.getStackTrace().isEmpty()) {
            List<CodeSuggestion> suggestions = createQuickFixes(context);
            if (!suggestions.isEmpty()) {
                builder.suggestions(suggestions);
            }
        }
        
        return builder.build();
    }
    
    /**
     * Create quick-fix suggestions from stack trace
     */
    private List<CodeSuggestion> createQuickFixes(DebugContext context) {
        List<CodeSuggestion> suggestions = new ArrayList<>();
        
        for (StackTraceInfo stack : context.getStackTrace()) {
            for (StackFrame frame : stack.getFrames()) {
                // Navigate to file location
                PsiFile[] files = FilenameIndex.getFilesByName(project, 
                    frame.getFileName(), GlobalSearchScope.projectScope(project));
                
                if (files.length > 0) {
                    String fixComment = String.format(
                        "// TODO: Fix potential %s at this location\n",
                        stack.getExceptionType()
                    );
                    
                    suggestions.add(new CodeSuggestion(
                        fixComment,
                        "Add fix comment for " + stack.getExceptionType(),
                        -1, // Will navigate to line
                        false
                    ));
                }
            }
        }
        
        return suggestions;
    }
    
    /**
     * Inner classes for debug context
     */
    private static class DebugContext {
        private String source;
        private String codeSnippet;
        private String fileName;
        private String language;
        private String consoleOutput;
        private String errorDescription;
        private int specificLine;
        private String lineContent;
        private List<StackTraceInfo> stackTrace = new ArrayList<>();
        
        public boolean isEmpty() {
            return codeSnippet == null && stackTrace.isEmpty() && consoleOutput == null;
        }
        
        // Getters and setters
        public String getSource() { return source; }
        public void setSource(String source) { this.source = source; }
        
        public String getCodeSnippet() { return codeSnippet; }
        public void setCodeSnippet(String codeSnippet) { this.codeSnippet = codeSnippet; }
        
        public String getFileName() { return fileName; }
        public void setFileName(String fileName) { this.fileName = fileName; }
        
        public String getLanguage() { return language; }
        public void setLanguage(String language) { this.language = language; }
        
        public String getConsoleOutput() { return consoleOutput; }
        public void setConsoleOutput(String consoleOutput) { this.consoleOutput = consoleOutput; }
        
        public String getErrorDescription() { return errorDescription; }
        public void setErrorDescription(String errorDescription) { this.errorDescription = errorDescription; }
        
        public int getSpecificLine() { return specificLine; }
        public void setSpecificLine(int specificLine) { this.specificLine = specificLine; }
        
        public String getLineContent() { return lineContent; }
        public void setLineContent(String lineContent) { this.lineContent = lineContent; }
        
        public List<StackTraceInfo> getStackTrace() { return stackTrace; }
        public void setStackTrace(List<StackTraceInfo> stackTrace) { this.stackTrace = stackTrace; }
    }
    
    private static class StackTraceInfo {
        private String exceptionType;
        private List<StackFrame> frames = new ArrayList<>();
        
        public String getExceptionType() { return exceptionType; }
        public void setExceptionType(String exceptionType) { this.exceptionType = exceptionType; }
        
        public List<StackFrame> getFrames() { return frames; }
        public void addFrame(StackFrame frame) { frames.add(frame); }
    }
    
    private static class StackFrame {
        private final String className;
        private final String methodName;
        private final String fileName;
        private final int lineNumber;
        
        public StackFrame(String className, String methodName, String fileName, int lineNumber) {
            this.className = className;
            this.methodName = methodName;
            this.fileName = fileName;
            this.lineNumber = lineNumber;
        }
        
        public String getClassName() { return className; }
        public String getMethodName() { return methodName; }
        public String getFileName() { return fileName; }
        public int getLineNumber() { return lineNumber; }
    }
}