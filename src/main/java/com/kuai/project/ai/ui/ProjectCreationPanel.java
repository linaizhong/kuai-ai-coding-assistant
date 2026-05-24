package com.kuai.project.ai.ui;

import com.intellij.icons.AllIcons;
import com.intellij.ide.impl.ProjectUtil;
import com.intellij.openapi.Disposable;
import com.intellij.openapi.actionSystem.*;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.Messages;
import com.intellij.ui.JBSplitter;
import com.intellij.ui.components.JBScrollPane;
import com.kuai.project.ai.models.ProjectConfig;
import com.kuai.project.ai.services.EnhancedCodeExtractor;
import com.kuai.project.ai.services.llm.LLMService;
import com.kuai.project.ai.services.llm.LLMServiceFactory;

import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

/**
 * Enhanced main panel for project creation with multi-provider LLM support
 * Addresses:
 * 1. Additional Request text combined with project config prompt
 * 2. Context logic preserved for follow-up requests
 * 3. Always show full responses and attempt file extraction
 */
public class ProjectCreationPanel extends JPanel implements Disposable {
    private final Project project;
    private final ProjectConfigPanel configPanel;
    private final ResponsePanel responsePanel;
    private final LLMServiceFactory serviceFactory;
    private JPanel toolbarPanel;
    private StringBuilder fullResponse;
    private boolean isGenerating = false;
    private ProjectConfig currentConfig;
    
    // Tracks conversation turns for multi-turn follow-up context
    private final StringBuilder conversationHistory = new StringBuilder();
    
    private static final boolean DEBUG = true;

    public ProjectCreationPanel(Project project) {
        this.project = project;
        this.serviceFactory = new LLMServiceFactory(project);
        this.configPanel = new ProjectConfigPanel(project);
        this.responsePanel = new ResponsePanel();
        this.fullResponse = new StringBuilder();
        
        setLayout(new BorderLayout());
        initComponents();
        setupRequestListener();
        
        logDebug("ProjectCreationPanel initialized with multi-provider support");
    }

    private void initComponents() {
        // Create toolbar
        toolbarPanel = createToolbar();
        add(toolbarPanel, BorderLayout.NORTH);

        // Create split pane - ResponsePanel on LEFT, ProjectConfigPanel on RIGHT
        JBSplitter splitter = new JBSplitter(false, 0.7f);
        
        // Enforce 400px maximum width with custom panel
        JPanel configWrapper = new JPanel(new BorderLayout()) {
            @Override
            public Dimension getPreferredSize() {
                Dimension size = super.getPreferredSize();
                size.width = 400; // Enforce 400px
                return size;
            }
            
            @Override
            public Dimension getMaximumSize() {
                Dimension size = super.getMaximumSize();
                size.width = 400; // Hard limit at 400px
                return size;
            }
            
            @Override
            public Dimension getMinimumSize() {
                Dimension size = super.getMinimumSize();
                size.width = 350; // Min 350px
                return size;
            }
        };
        
        // Add config panel with scroll support
        JBScrollPane configScrollPane = new JBScrollPane(configPanel);
        configScrollPane.setBorder(BorderFactory.createEmptyBorder());
        configScrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        configScrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        configWrapper.add(configScrollPane, BorderLayout.CENTER);
        
        // Setup splitter
        splitter.setFirstComponent(responsePanel);     // LEFT side
        splitter.setSecondComponent(configWrapper);    // RIGHT side (400px max)
        splitter.setHonorComponentsMinimumSize(true);
        
        add(splitter, BorderLayout.CENTER);
        
        logDebug("UI components initialized - ResponsePanel on left, ProjectConfigPanel on right (max 400px)");
    }


    private JPanel createToolbar() {
        JPanel toolbar = new JPanel(new BorderLayout());
        toolbar.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));

        DefaultActionGroup actionGroup = new DefaultActionGroup();
        actionGroup.add(new GenerateAction());
        actionGroup.add(new SaveFilesAction());
        actionGroup.add(new ClearContextAction()); // CHANGED: ClearContextAction instead of ClearAction
        
        ActionToolbar actionToolbar = ActionManager.getInstance()
                .createActionToolbar("ProjectCreationToolbar", actionGroup, true);
        actionToolbar.setTargetComponent(this);
        
        toolbar.add(actionToolbar.getComponent(), BorderLayout.WEST);
        
        return toolbar;
    }

    private void setupRequestListener() {
        logDebug("Setting up request listener for follow-up requests");
        responsePanel.setRequestListener((requestText, includeContext, includeChatContext) -> {
            logDebug("Follow-up request received. Include context: " + includeContext + ", Include chat context: " + includeChatContext + ", Request: " + requestText);
            handleFollowUpRequest(requestText, includeContext, includeChatContext);
        });
    }

    /**
     * Handle follow-up requests with context logic preserved from previous version
     */
    private void handleFollowUpRequest(String requestText, boolean includeContext, boolean includeChatContext) {
        if (isGenerating) {
            logDebug("Already generating, skipping request");
            Messages.showWarningDialog(project, 
                "Please wait for the current generation to complete.", 
                "Already Generating");
            return;
        }
        
        currentConfig = configPanel.getProjectConfig();
        
        if (!validateConfig(currentConfig)) {
            return;
        }
        
        // Append separator for follow-up request
        responsePanel.appendText("\n\n" + "=".repeat(80) + "\n");
        responsePanel.appendText(">>> Follow-up Request\n");
        responsePanel.appendText("=".repeat(80) + "\n\n");
        
        isGenerating = true;
        responsePanel.setRequestEnabled(false);

        // Build prompt based on which context flags are set
        String fullPrompt;
        if (includeContext) {
            // Include project context + optional chat history + code generation instructions
            StringBuilder contextBuilder = new StringBuilder();
            contextBuilder.append(createMinimalContext(currentConfig));
            
            // Also include chat history if that checkbox is also ticked
            if (includeChatContext) {
                String priorTurns = conversationHistory.toString().trim();
                if (!priorTurns.isEmpty()) {
                    contextBuilder.append("\n=== CONVERSATION HISTORY ===\n")
                                  .append(priorTurns)
                                  .append("\n");
                }
            }
            
            fullPrompt = contextBuilder.toString() +
                    "\n\n=== REQUEST ===\n" +
                    "IMPORTANT: Generate ACTUAL CODE FILES, not instructions or explanations.\n" +
                    "For each file, use this format exactly:\n" +
                    "```filename: path/to/file.ext\n" +
                    "file content\n" +
                    "```\n\n" +
                    requestText +
                    "\n=== END REQUEST ===\n";
            logDebug("Follow-up request WITH project context (chat: " + includeChatContext + ") (length: " + fullPrompt.length() + ")");
        } else if (includeChatContext) {
            // Chat history only, NO code generation instructions - normal conversation
            String priorTurns = conversationHistory.toString().trim();
            if (!priorTurns.isEmpty()) {
                fullPrompt = "=== CONVERSATION HISTORY ===\n" +
                        priorTurns + "\n\n" +
                        requestText;
            } else {
                fullPrompt = requestText;
            }
            logDebug("Follow-up request WITH chat context only (normal conversation) (length: " + fullPrompt.length() + ")");
        } else {
            // No context: send as normal chat without code generation instructions
            fullPrompt = requestText;
            logDebug("Follow-up request WITHOUT context (normal chat) (length: " + fullPrompt.length() + ")");
        }
        
        // Save this user turn to conversation history
        conversationHistory.append("User: ").append(requestText).append("\n\n");
        
        // Generate response - only expect code files when project context is included
        generateWithLLM(fullPrompt, currentConfig, true, includeContext);
    }

    /**
     * Create minimal context for follow-up requests (PRESERVED from previous version)
     */
    private String createMinimalContext(ProjectConfig config) {
        return config.getContextSummary();
    }

    /**
     * Validate project configuration
     */
    private boolean validateConfig(ProjectConfig config) {
        if (!config.isValid()) {
            String error = config.getValidationError();
            Messages.showErrorDialog(project, error, "Validation Error");
            return false;
        }
        return true;
    }

    /**
     * Action to generate initial project
     */
    private class GenerateAction extends AnAction {
        public GenerateAction() {
            super("Generate Project", "Generate project files using AI", AllIcons.Actions.Execute);
        }

        @Override
        public void actionPerformed(AnActionEvent e) {
            logDebug("Generate button clicked");
            
            if (isGenerating) {
                Messages.showWarningDialog(project, 
                    "Generation already in progress.", 
                    "Please Wait");
                return;
            }
            
            currentConfig = configPanel.getProjectConfig();
            
            if (!validateConfig(currentConfig)) {
                return;
            }
            
            // Show confirmation
            int result = Messages.showYesNoDialog(
                project,
                "Generate project with the following configuration?\n\n" +
                "Type: " + currentConfig.getProjectType() + "\n" +
                "Name: " + currentConfig.getProjectName() + "\n" +
                "Folder: " + currentConfig.getProjectFolder() + "\n" +
                "Provider: " + currentConfig.getProvider().getDisplayName() + "\n" +
                "Model: " + currentConfig.getModelName(),
                "Confirm Generation",
                Messages.getQuestionIcon()
            );
            
            if (result != Messages.YES) {
                return;
            }
            
            // Clear and start generation
            responsePanel.clear();
            fullResponse = new StringBuilder();
            
            isGenerating = true;
            responsePanel.setRequestEnabled(false);

            // CONCERN 1: Combine project config prompt with additional request text
            String basePrompt = currentConfig.toPrompt();
            String additionalRequest = responsePanel.getRequestInput().trim();
            
            String fullPrompt;
            if (!additionalRequest.isEmpty()) {
                // Combine base prompt with additional request
                fullPrompt = basePrompt + 
                    "\n\n=== ADDITIONAL REQUIREMENTS ===\n" + 
                    additionalRequest + 
                    "\n=== END ADDITIONAL REQUIREMENTS ===\n";
                logDebug("Combined prompt with additional request (total length: " + fullPrompt.length() + ")");
            } else {
                fullPrompt = basePrompt;
                logDebug("Using base prompt only (length: " + fullPrompt.length() + ")");
            }
            
            // For initial generation, we always want code generation
            generateWithLLM(fullPrompt, currentConfig, false, true);
        }
    }

    /**
     * Generate content using the configured LLM service
     * Modified to handle both code generation and normal chat modes
     */
    private void generateWithLLM(String prompt, ProjectConfig config, boolean isFollowUp, boolean expectsCode) {
        try {
            // Get the service for the selected provider
            LLMService service = serviceFactory.getService(config.getProvider());
            
            // Create request configuration with appropriate system prompt
            String systemPrompt;
            if (expectsCode) {
                systemPrompt = "You are an expert software developer. Generate complete, " +
                    "production-ready code files. Always include filenames in your code blocks.";
            } else {
                // For normal chat, use a more general assistant role
                systemPrompt = "You are a helpful programming assistant. Answer questions and provide help with coding.";
            }
            
            LLMService.RequestConfig requestConfig = new LLMService.RequestConfig(config.getModelName())
                .temperature(0.3)  // Lower temperature for more consistent code generation
                .maxTokens(4096)
                .systemPrompt(systemPrompt)
                .stream(true);
            
            // Call the service
            service.generateStream(
                prompt,
                requestConfig,
                // onChunk - CONCERN 2: Always show full response
                chunk -> {
                    fullResponse.append(chunk);
                    responsePanel.appendText(chunk);
                },
                // onComplete
                () -> {
                    logDebug("Generation completed");
                    SwingUtilities.invokeLater(() -> {
                        isGenerating = false;
                        responsePanel.setRequestEnabled(true);
                        responsePanel.appendText("\n\n✅ Generation completed!\n");
                        
                        // Save assistant response to conversation history
                        if (isFollowUp) {
                            conversationHistory.append("Assistant: ")
                                .append(fullResponse.toString().trim())
                                .append("\n\n");
                        }
                        
                        // CONCERN 2: Always attempt file extraction with confirmation
                        // For follow-up without context, only extract if there are files
                        processResponseForFiles(config, isFollowUp, expectsCode);
                    });
                },
                // onError
                error -> {
                    logDebug("Generation error: " + error);
                    SwingUtilities.invokeLater(() -> {
                        isGenerating = false;
                        responsePanel.setRequestEnabled(true);
                        responsePanel.showError(error);
                        Messages.showErrorDialog(project, 
                            "Error generating code:\n" + error, 
                            "Generation Error");
                    });
                }
            );
            
        } catch (Exception ex) {
            logDebug("Exception in generateWithLLM: " + ex.getMessage());
            isGenerating = false;
            responsePanel.setRequestEnabled(true);
            responsePanel.showError(ex.getMessage());
            Messages.showErrorDialog(project, 
                "Error: " + ex.getMessage(), 
                "Error");
        }
    }

    /**
     * Process the AI response to extract and save code files
     * CONCERN 2: Always attempt extraction and show confirmation dialog
     * Modified to handle both code-expected and normal chat modes
     */
    private void processResponseForFiles(ProjectConfig config, boolean isFollowUp, boolean expectsCode) {
        String response = fullResponse.toString();
        
        if (response.trim().isEmpty()) {
            logDebug("Response is empty, skipping file extraction");
            return;
        }
        
        logDebug("Processing response for files (isFollowUp: " + isFollowUp + ", expectsCode: " + expectsCode + ")");
        
        // Always check for code files in the response, regardless of mode
        try {
            List<EnhancedCodeExtractor.CodeFile> files = 
                EnhancedCodeExtractor.extractCodeFiles(response);
            
            if (files.isEmpty()) {
                // No files found
                if (expectsCode) {
                    // We expected code but didn't get any
                    responsePanel.appendText("\n--- Checking for Files ---\n");
                    responsePanel.appendText("⚠️  No code files detected in the response.\n");
                    logDebug("No files extracted from response");
                    
                    if (!isFollowUp) {
                        // Only show retry dialog for initial generation (not follow-up chats)
                        int retry = Messages.showYesNoDialog(project,
                            "No code files were detected in the AI response.\n" +
                            "The AI may have provided instructions instead of code.\n\n" +
                            "Would you like to try again?",
                            "No Files Detected",
                            Messages.getQuestionIcon());
                        
                        if (retry == Messages.YES) {
                            responsePanel.appendText("\nTip: Try being more specific in your request.\n");
                        }
                    }
                } else {
                    // Normal chat mode, no files expected - just continue
                    logDebug("Normal chat response, no files expected");
                }
                return;
            }
            
            // Files found! Show preview and confirmation dialog
            responsePanel.appendText("\n--- Found Code Files ---\n");
            String preview = getFileListPreview(files);
            responsePanel.appendText("✅ Found " + files.size() + " file(s):\n" + preview + "\n");
            
            // ALWAYS show confirmation dialog with file list when files are detected
            int result = Messages.showYesNoDialog(
                project,
                "Detected " + files.size() + " code file(s) in the response.\n\n" +
                "Files to be created:\n" + preview +
                "\nSave to: " + config.getProjectFolder() + "\n\n" +
                "Proceed with save?",
                "Save Detected Files",
                Messages.getQuestionIcon()
            );
            
            if (result != Messages.YES) {
                responsePanel.appendText("❌ Save cancelled by user.\n");
                logDebug("User cancelled file save");
                return;
            }
            
            // Save files
            String projectFolder = config.getProjectFolder();
            int savedCount = EnhancedCodeExtractor.saveFilesToFolder(projectFolder, files);
            
            String summary = EnhancedCodeExtractor.generateSummary(files, savedCount);
            responsePanel.appendText(summary);
            
            if (savedCount > 0) {
                responsePanel.appendText("\n✅ Successfully created " + savedCount + " file(s) in:\n");
                responsePanel.appendText("   " + projectFolder + "\n");
                
                // Refresh project
                refreshProject();
                
                // Offer to open project (only for initial generation)
                if (!isFollowUp) {
                    offerToOpenProject(projectFolder);
                }
            } else {
                Messages.showWarningDialog(project,
                    "No files were saved. Check the log for errors.",
                    "Save Failed");
            }
            
        } catch (IOException ex) {
            logDebug("Error saving files: " + ex.getMessage());
            responsePanel.appendText("❌ Error saving files: " + ex.getMessage() + "\n");
            Messages.showErrorDialog(project,
                "Error saving files:\n" + ex.getMessage(),
                "Save Error");
        } catch (Exception ex) {
            logDebug("Error extracting files: " + ex.getMessage());
            // Don't show error for normal chat responses that don't contain code
            if (expectsCode) {
                responsePanel.appendText("⚠️  Error checking for files: " + ex.getMessage() + "\n");
            }
        }
    }

    /**
     * Offer to open the generated project
     */
    private void offerToOpenProject(String projectPath) {
        int result = Messages.showYesNoDialog(
            project,
            "Project files created successfully!\n\nWould you like to open the project now?",
            "Open Project",
            Messages.getQuestionIcon()
        );
        
        if (result == Messages.YES) {
            openProjectInCurrentInstance(projectPath);
        }
    }

    /**
     * Generate a preview of file list for the dialog
     */
    private String getFileListPreview(List<EnhancedCodeExtractor.CodeFile> files) {
        StringBuilder preview = new StringBuilder();
        int maxFilesToShow = 15;
        
        for (int i = 0; i < Math.min(files.size(), maxFilesToShow); i++) {
            EnhancedCodeExtractor.CodeFile file = files.get(i);
            String filename = file.getFilename();
            String type = file.getFileType();
            preview.append("  • ").append(filename).append(" (").append(type).append(")\n");
        }
        
        if (files.size() > maxFilesToShow) {
            preview.append("  ... and ").append(files.size() - maxFilesToShow).append(" more files\n");
        }
        
        return preview.toString();
    }

    /**
     * Action to manually save files from the response
     */
    private class SaveFilesAction extends AnAction {
        public SaveFilesAction() {
            super("Save Files", "Extract and save code files from response", 
                AllIcons.Actions.MenuSaveall);
        }

        @Override
        public void actionPerformed(AnActionEvent e) {
            logDebug("Save Files button clicked");
            ProjectConfig config = configPanel.getProjectConfig();
            
            if (!validateConfig(config)) {
                return;
            }
            
            if (fullResponse.length() == 0) {
                Messages.showErrorDialog(project, 
                    "No response to extract files from. Please generate first.", 
                    "No Response");
                return;
            }
            
            // Always process with confirmation dialog, expecting code
            processResponseForFiles(config, true, true);
        }
    }

    /**
     * Refresh the current project to show new files
     */
    private void refreshProject() {
        logDebug("Refreshing project");
        ApplicationManager.getApplication().invokeLater(() -> {
            try {
                project.getProjectFile().refresh(false, true);
                
                String projectFolder = configPanel.getProjectConfig().getProjectFolder();
                if (projectFolder != null && !projectFolder.trim().isEmpty()) {
                    Path projectPath = Paths.get(projectFolder);
                    com.intellij.openapi.vfs.LocalFileSystem.getInstance()
                        .refreshAndFindFileByPath(projectPath.toAbsolutePath().toString());
                }
                
                responsePanel.appendText("\n✓ Project refreshed.\n");
                logDebug("Project refresh completed");
                
            } catch (Exception ex) {
                logDebug("Error refreshing project: " + ex.getMessage());
            }
        });
    }

    /**
     * Open the newly created project in the current IntelliJ instance
     */
    private void openProjectInCurrentInstance(String projectPath) {
        logDebug("Opening project: " + projectPath);
        ApplicationManager.getApplication().invokeLater(() -> {
            try {
                Path path = Paths.get(projectPath);
                File projectDir = path.toFile();
                
                if (!projectDir.exists() || !projectDir.isDirectory()) {
                    Messages.showErrorDialog(project,
                        "Project directory does not exist: " + projectPath,
                        "Cannot Open Project");
                    return;
                }
                
                // Check if it's a valid project directory
                File pomFile = new File(projectDir, "pom.xml");
                File gradleFile = new File(projectDir, "build.gradle");
                File gradleKtsFile = new File(projectDir, "build.gradle.kts");
                
                if (!pomFile.exists() && !gradleFile.exists() && !gradleKtsFile.exists()) {
                    File ideaDir = new File(projectDir, ".idea");
                    if (!ideaDir.exists()) {
                        ideaDir.mkdirs();
                    }
                }
                
                ProjectUtil.openOrImport(path, project, false);
                logDebug("Project opened successfully");
                
            } catch (Exception ex) {
                logDebug("Error opening project: " + ex.getMessage());
                Messages.showErrorDialog(project,
                    "Failed to open project: " + ex.getMessage() + "\n\n" +
                    "You can manually open the project from: " + projectPath,
                    "Error Opening Project");
            }
        });
    }

    /**
     * CHANGED: Action to clear the context (chat history)
     * Previously: ClearAction (Clear Response)
     */
    private class ClearContextAction extends AnAction {
        public ClearContextAction() {
            super("Clear Context", "Clear the chat history and context", AllIcons.Actions.GC);
        }

        @Override
        public void actionPerformed(AnActionEvent e) {
            int result = Messages.showYesNoDialog(
                project,
                "Are you sure you want to clear the chat history and context?\n" +
                "This will remove all conversation history but keep project configuration.",
                "Clear Context",
                Messages.getQuestionIcon()
            );
            
            if (result == Messages.YES) {
                responsePanel.clear();
                responsePanel.clearRequestInput();
                fullResponse = new StringBuilder();
                conversationHistory.setLength(0);  // Clear conversation history too
                isGenerating = false;
                responsePanel.setRequestEnabled(true);
                logDebug("Chat context cleared");
            }
        }
    }

    /**
     * Get the response text
     */
    public String getResponseText() {
        return fullResponse.toString();
    }
    
    /**
     * Debug logging
     */
    private void logDebug(String message) {
        if (DEBUG) {
            System.out.println("[ProjectCreationPanel] " + message);
        }
    }

    @Override
    public void dispose() {
        logDebug("ProjectCreationPanel disposed");
        if (serviceFactory != null) {
            serviceFactory.clearCache();
        }
    }
}