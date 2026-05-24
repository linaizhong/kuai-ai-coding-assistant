package com.kuai.project.ai.skills;

import com.intellij.openapi.project.Project;
import com.intellij.psi.PsiFile;
import com.kuai.project.ai.services.EnhancedCodeExtractor;
import com.kuai.project.ai.services.llm.StreamController;
import com.kuai.project.ai.skills.definition.SkillDefinition;
import com.kuai.project.ai.skills.definition.SkillDefinition.ParameterDefinition;
import com.kuai.project.ai.skills.definition.SkillDefinition.OutputHandling;
import com.kuai.project.ai.skills.external.CommandExecutor;
import com.kuai.project.ai.skills.external.ExternalActionManager;
import com.kuai.project.ai.skills.external.ProcessOutput;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * A skill instance created from a JSON definition at runtime
 * Now supports external command execution
 */
public class DynamicSkill extends BaseSkill {
    
    private final SkillDefinition definition;
    private final ExternalActionManager externalActionManager;
    private final CommandExecutor commandExecutor;
    
    public DynamicSkill(Project project, SkillDefinition definition) {
        super(project,
            definition.getId(),
            definition.getName(),
            definition.getDescription(),
            SkillCategory.valueOf(definition.getCategory()),
            definition.getTags() != null ? 
                definition.getTags().toArray(new String[0]) : 
                new String[0]);
        this.definition = definition;
        this.externalActionManager = new ExternalActionManager(project);
        this.commandExecutor = new CommandExecutor();
    }
    
    @Override
    public List<SkillParameter> getRequiredParameters() {
        if (definition.getParameters() == null || definition.getParameters().isEmpty()) {
            return new ArrayList<>();
        }
        
        return definition.getParameters().stream()
            .map(this::convertParameter)
            .collect(Collectors.toList());
    }
    
    private SkillParameter convertParameter(ParameterDefinition paramDef) {
        SkillParameter.Builder builder = new SkillParameter.Builder()
            .name(paramDef.getName())
            .displayName(paramDef.getDisplayName() != null ? paramDef.getDisplayName() : paramDef.getName())
            .type(convertParameterType(paramDef.getType()))
            .description(paramDef.getDescription() != null ? paramDef.getDescription() : "")
            .defaultValue(paramDef.getDefaultValue() != null ? paramDef.getDefaultValue() : "")
            .required(paramDef.isRequired());
        
        if (paramDef.getOptions() != null && !paramDef.getOptions().isEmpty()) {
            builder.options(paramDef.getOptions().toArray(new String[0]));
        }
        
        return builder.build();
    }
    
    private SkillParameter.ParameterType convertParameterType(String type) {
        if (type == null) return SkillParameter.ParameterType.STRING;
        
        switch (type.toUpperCase()) {
            case "STRING": return SkillParameter.ParameterType.STRING;
            case "TEXT": return SkillParameter.ParameterType.TEXT;
            case "NUMBER": return SkillParameter.ParameterType.NUMBER;
            case "BOOLEAN": return SkillParameter.ParameterType.BOOLEAN;
            case "ENUM": return SkillParameter.ParameterType.ENUM;
            case "CODE_SELECTION": return SkillParameter.ParameterType.CODE_SELECTION;
            case "FILE_PATH": return SkillParameter.ParameterType.FILE_PATH;
            default: return SkillParameter.ParameterType.STRING;
        }
    }
    
    @Override
    public boolean isApplicable(SkillContext context) {
        var requirements = definition.getContextRequirements();
        if (requirements == null) return true;
        
        // Check selection requirement
        if (requirements.isRequiresSelection()) {
            if (context.getSelectedText() == null || context.getSelectedText().isEmpty()) {
                return false;
            }
            
            if (requirements.getMinSelectionLength() > 0 && 
                context.getSelectedText().length() < requirements.getMinSelectionLength()) {
                return false;
            }
        }
        
        // Check language requirements
        if (requirements.getAllowedLanguages() != null && 
            !requirements.getAllowedLanguages().isEmpty()) {
            String lang = context.getLanguage();
            if (lang == null) return false;
            
            boolean allowed = false;
            for (String allowedLang : requirements.getAllowedLanguages()) {
                if (lang.equalsIgnoreCase(allowedLang) || 
                    lang.toUpperCase().contains(allowedLang.toUpperCase())) {
                    allowed = true;
                    break;
                }
            }
            if (!allowed) return false;
        }
        
        // Check project requirement
        if (requirements.isRequiresProject() && context.getProjectConfig() == null) {
            return false;
        }
        
        return true;
    }
    
    @Override
    public CompletableFuture<SkillResult> execute(SkillContext context, StreamController controller) {
        // Check if this is an external command skill (based on tags or naming convention)
        if (isExternalCommandSkill()) {
            return executeExternalCommand(context);
        }
        
        // Otherwise, treat as normal LLM-based skill
        String prompt = renderTemplate(context);
        return executeLLM(prompt, controller)
            .thenApply(response -> processLLMResponse(response, context));
    }
    
    /**
     * Check if this skill should be executed as an external command
     */
    private boolean isExternalCommandSkill() {
        // Check tags for external indicator
        if (definition.getTags() != null) {
            for (String tag : definition.getTags()) {
                if ("external".equalsIgnoreCase(tag)) {
                    return true;
                }
            }
        }
        
        // Check if the skill ID suggests an external tool
        String id = definition.getId();
        return id.contains("git") || id.contains("maven") || id.contains("docker") ||
               id.contains("gradle") || id.contains("npm") || id.contains("http");
    }
    
    /**
     * Execute an external command based on skill parameters
     */
    private CompletableFuture<SkillResult> executeExternalCommand(SkillContext context) {
        String id = definition.getId();
        
        // Build command based on skill type
        String[] command = buildCommand(id, context);
        if (command == null || command.length == 0) {
            return CompletableFuture.completedFuture(
                new SkillResult.Builder()
                    .text("❌ Unable to build command for skill: " + definition.getName())
                    .build()
            );
        }
        
        // Get the primary tool name for availability check
        String toolName = getToolName(id);
        if (toolName != null && !externalActionManager.isToolAvailable(toolName)) {
            String path = externalActionManager.getToolPath(toolName);
            return CompletableFuture.completedFuture(
                new SkillResult.Builder()
                    .text("❌ " + toolName + " not found at: " + path + "\n\n" +
                          "Please install " + toolName + " or configure the correct path in Tools settings.")
                    .build()
            );
        }
        
        // Execute the command
        String workingDir = project.getBasePath();
        
        return commandExecutor.execute(command, workingDir)
            .thenApply(this::formatCommandOutput)
            .exceptionally(error -> {
                return new SkillResult.Builder()
                    .text("❌ Command execution failed: " + error.getMessage())
                    .build();
            });
    }
    
    /**
     * Get the tool name for availability checking
     */
    private String getToolName(String skillId) {
        if (skillId.contains("git")) return "git";
        if (skillId.contains("maven")) return "mvn";
        if (skillId.contains("gradle")) return "gradle";
        if (skillId.contains("docker")) return "docker";
        if (skillId.contains("npm")) return "npm";
        if (skillId.contains("http")) return "curl";
        return null;
    }
    
    /**
     * Build command array based on skill type and parameters
     */
    private String[] buildCommand(String skillId, SkillContext context) {
        List<String> cmdList = new ArrayList<>();
        
        if (skillId.contains("git")) {
            String operation = context.getParameter("operation", "status");
            cmdList.add("git");
            cmdList.add(operation);
            
            if ("commit".equals(operation)) {
                String message = context.getParameter("message", "");
                if (!message.isEmpty()) {
                    cmdList.add("-m");
                    cmdList.add(message);
                }
            }
            
        } else if (skillId.contains("maven")) {
            String goal = context.getParameter("goal", "compile");
            boolean skipTests = context.getParameter("skipTests", false);
            
            cmdList.add("mvn");
            cmdList.add(goal);
            if (skipTests) {
                cmdList.add("-DskipTests");
            }
            
        } else if (skillId.contains("gradle")) {
            String task = context.getParameter("task", "build");
            cmdList.add("gradle");
            cmdList.add(task);
            
        } else if (skillId.contains("docker")) {
            String operation = context.getParameter("operation", "ps");
            cmdList.add("docker");
            
            if ("ps".equals(operation)) {
                cmdList.add("ps");
                cmdList.add("-a");
            } else if ("images".equals(operation)) {
                cmdList.add("images");
            } else if ("build".equals(operation)) {
                cmdList.add("build");
                String image = context.getParameter("image", "");
                if (!image.isEmpty()) {
                    cmdList.add("-t");
                    cmdList.add(image);
                }
                cmdList.add(".");
            } else if ("run".equals(operation)) {
                cmdList.add("run");
                String image = context.getParameter("image", "");
                if (!image.isEmpty()) {
                    cmdList.add(image);
                }
            }
            
        } else if (skillId.contains("npm")) {
            String command = context.getParameter("command", "install");
            cmdList.add("npm");
            cmdList.add(command);
            
            if ("run".equals(command)) {
                String script = context.getParameter("script", "");
                if (!script.isEmpty()) {
                    cmdList.add(script);
                }
            }
            
        } else if (skillId.contains("http")) {
            String method = context.getParameter("method", "GET");
            String url = context.getParameter("url", "");
            
            cmdList.add("curl");
            cmdList.add("-X");
            cmdList.add(method);
            cmdList.add("-i");
            cmdList.add(url);
        }
        
        return cmdList.toArray(new String[0]);
    }
    
    /**
     * Format command output for display
     */
    private SkillResult formatCommandOutput(ProcessOutput output) {
        StringBuilder result = new StringBuilder();
        
        if (output.isSuccess()) {
            result.append("✅ **Command executed successfully**\n\n");
        } else {
            result.append("❌ **Command failed** (exit code: ").append(output.getExitCode()).append(")\n\n");
        }
        
        String stdout = output.getStdout().trim();
        String stderr = output.getStderr().trim();
        
        if (!stdout.isEmpty()) {
            result.append("**Output:**\n```\n").append(stdout).append("\n```\n");
        }
        
        if (!stderr.isEmpty()) {
            if (!stdout.isEmpty()) result.append("\n");
            result.append("**Errors:**\n```\n").append(stderr).append("\n```\n");
        }
        
        if (stdout.isEmpty() && stderr.isEmpty()) {
            result.append("*(No output)*\n");
        }
        
        return new SkillResult.Builder()
            .text(result.toString())
            .metadata("exitCode", output.getExitCode())
            .metadata("success", output.isSuccess())
            .build();
    }
    
    /**
     * Process LLM response for text-based skills
     */
    private SkillResult processLLMResponse(String response, SkillContext context) {
        SkillResult.Builder builder = new SkillResult.Builder()
            .metadata("skill", definition.getId())
            .metadata("dynamic", true);
        
        // Handle output based on definition
        OutputHandling outputHandling = definition.getOutputHandling();
        if (outputHandling != null) {
            String type = outputHandling.getType() != null ? outputHandling.getType() : "text";
            
            switch (type.toLowerCase()) {
                case "code":
                    builder.suggestion(new CodeSuggestion(
                        response,
                        definition.getName() + " result",
                        -1,
                        outputHandling.isInsertAtCursor()
                    ));
                    builder.text("✅ " + definition.getName() + " completed. Check the code suggestion below.");
                    break;
                    
                case "file":
                    var files = EnhancedCodeExtractor.extractCodeFiles(response);
                    if (!files.isEmpty()) {
                        List<FileChange> changes = files.stream()
                            .map(f -> new FileChange(
                                FileChange.ChangeType.CREATE,
                                f.getFilename(),
                                f.getContent(),
                                null))
                            .collect(Collectors.toList());
                        builder.fileChanges(changes);
                        builder.text("✅ Generated " + files.size() + " file(s)");
                    } else {
                        builder.text(response);
                    }
                    break;
                    
                case "multiple":
                    var multipleFiles = EnhancedCodeExtractor.extractCodeFiles(response);
                    if (!multipleFiles.isEmpty()) {
                        List<FileChange> changes = multipleFiles.stream()
                            .map(f -> new FileChange(
                                FileChange.ChangeType.CREATE,
                                f.getFilename(),
                                f.getContent(),
                                null))
                            .collect(Collectors.toList());
                        builder.fileChanges(changes);
                    }
                    
                    if (response.contains("```") && response.contains("```")) {
                        String code = extractFirstCodeBlock(response);
                        if (code != null) {
                            builder.suggestion(new CodeSuggestion(
                                code,
                                "Generated code",
                                -1,
                                false
                            ));
                        }
                    }
                    
                    builder.multiple();
                    builder.text(response);
                    break;
                    
                case "text":
                default:
                    builder.text(response);
                    break;
            }
        } else {
            builder.text(response);
        }
        
        return builder.build();
    }
    
    private String renderTemplate(SkillContext context) {
        String template = definition.getTemplate();
        if (template == null || template.isEmpty()) {
            return "";
        }
        
        String result = template;
        
        // Replace {{code}} with selected text
        if (result.contains("{{code}}")) {
            String selectedText = context.getSelectedText();
            if (selectedText != null && !selectedText.isEmpty()) {
                result = result.replace("{{code}}", selectedText);
            } else {
                PsiFile psiFile = context.getPsiFile();
                if (psiFile != null) {
                    String fileContent = psiFile.getText();
                    result = result.replace("{{code}}", fileContent);
                } else {
                    result = result.replace("{{code}}", "// No code selected or found in current file");
                }
            }
        }
        
        // Replace {{language}} with current language
        if (result.contains("{{language}}")) {
            String language = context.getLanguage();
            if (language != null) {
                result = result.replace("{{language}}", language.toLowerCase());
            } else {
                result = result.replace("{{language}}", "java");
            }
        }
        
        // Replace parameter values
        for (Map.Entry<String, Object> entry : context.getParameters().entrySet()) {
            String placeholder = "{{" + entry.getKey() + "}}";
            if (result.contains(placeholder)) {
                String value = entry.getValue() != null ? entry.getValue().toString() : "";
                result = result.replace(placeholder, value);
            }
        }
        
        return result;
    }
    
    private String extractFirstCodeBlock(String response) {
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile(
            "```(?:\\w+)?\\n([\\s\\S]*?)```", java.util.regex.Pattern.MULTILINE
        );
        java.util.regex.Matcher matcher = pattern.matcher(response);
        if (matcher.find()) {
            return matcher.group(1).trim();
        }
        return null;
    }
}