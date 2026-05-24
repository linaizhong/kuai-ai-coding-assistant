package com.kuai.project.ai.ui;

import com.intellij.icons.AllIcons;
import com.intellij.ide.impl.ProjectUtil;
import com.intellij.ide.util.PropertiesComponent;
import com.intellij.openapi.Disposable;
import com.intellij.openapi.actionSystem.*;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.MessageType;
import com.intellij.openapi.ui.Messages;
import com.intellij.openapi.ui.Splitter;
import com.intellij.ui.components.JBCheckBox;
import com.intellij.ui.components.JBScrollPane;
import com.intellij.ui.components.JBTextArea;
import com.intellij.util.ui.JBUI;
import com.kuai.project.ai.deepseek.DeepSeekDecision;
import com.kuai.project.ai.deepseek.DeepSeekModule;
import com.kuai.project.ai.deepseek.DeepSeekSessionManager;
import com.kuai.project.ai.models.ProjectConfig;
import com.kuai.project.ai.services.ConversationManager;
import com.kuai.project.ai.services.EnhancedCodeExtractor;
import com.kuai.project.ai.services.TemplateManager;
import com.kuai.project.ai.services.llm.LLMService;
import com.kuai.project.ai.services.llm.LLMServiceFactory;
import com.kuai.project.ai.debug.integration.DebugIntegrationHelper;
import org.jetbrains.annotations.NotNull;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.text.DefaultCaret;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Redesigned AI Assistant Panel with 3-column layout:
 * - Left: Conversation History (collapsible) with just buttons (no duplicate title)
 * - Middle: Chat Response (always visible) with toolbar at top (without New button)
 * - Right: Project Configuration (collapsible)
 */
public class AIAssistantPanel extends JPanel implements Disposable {

    private static final String PREF_LEFT_PANEL_VISIBLE = "kuai.ai.left.panel.visible";
    private static final String PREF_LEFT_PANEL_WIDTH = "kuai.ai.left.panel.width";
    private static final int DEFAULT_PANEL_WIDTH = 250;
    private static final int MIN_PANEL_WIDTH = 200;
    private static final int MAX_PANEL_WIDTH = 400;

    private final Project project;
    private final LLMServiceFactory serviceFactory;
    private final ConversationManager conversationManager;
    private final TemplateManager templateManager;
    private final PropertiesComponent propertiesComponent;

    // Main panels
    private JPanel leftPanel;
    private JPanel middlePanel;
    private Splitter leftSplitter;

    // Left panel components
    private ConversationPanel conversationPanel;
    private AtomicBoolean leftPanelVisible = new AtomicBoolean(true);
    private JButton leftNewButton;
    private JButton leftRefreshButton;

    // Middle panel components
    private JPanel middleToolbarPanel;
    private JTextPane responseArea;
    private JBScrollPane responseScrollPane;
    private JBTextArea requestInputArea;
    private JLabel statusLabel;
    private JButton sendButton;
    private JButton clearButton;
    private JButton settingsButton;        // Uses AllIcons.General.Settings
    private JButton saveConvButton;
    private JButton exportButton;
    private JButton debugButton;           // Debug This — via DebugIntegrationHelper
    
    // UPDATED: Checkbox defaults changed
    private JBCheckBox includeProjectContextCheckbox;  // Now defaults to false (unticked)
    private JBCheckBox includeChatContextCheckbox;     // Now defaults to true (ticked)
    private JBCheckBox saveToHistoryCheckbox;          // Kept as true

    // ===== NEW: DeepSeek buttons =====
    private JButton newModuleButton;
    private JButton summarizeButton;
    private JButton recordDecisionButton;
    // ===== END NEW =====

    // Right panel components - ProjectConfigPanel is now hosted in the Planning tab.
    // AIAssistantPanel holds only a reference (injected via setProjectConfigPanel).
    private ProjectConfigPanel projectConfigPanel;

    // State
    private boolean isGenerating = false;
    private ProjectConfig currentConfig;
    private StringBuilder fullResponse = new StringBuilder();
    private final StringBuilder conversationHistory = new StringBuilder();
    private double temperature = 0.7;
    private int maxTokens = 2000;
    private boolean streamingEnabled = true;
    private static final boolean DEBUG = true;

    public AIAssistantPanel(Project project) {
        this.project = project;
        this.serviceFactory = new LLMServiceFactory(project);
        this.conversationManager = new ConversationManager(project);
        this.templateManager = new TemplateManager(project);
        this.propertiesComponent = PropertiesComponent.getInstance(project);
        
        // Load saved generation parameters
        loadGenerationParameters();
        
        // Load saved panel visibility states
        loadPanelStates();

        setLayout(new BorderLayout());
        initComponents();
        logDebug("AIAssistantPanel initialized with 3-column layout");
    }

    private void loadGenerationParameters() {
        String tempStr = propertiesComponent.getValue("llm.parameter.temperature", "0.7");
        try {
            temperature = Double.parseDouble(tempStr);
        } catch (NumberFormatException e) {
            temperature = 0.7;
        }
        
        String tokensStr = propertiesComponent.getValue("llm.parameter.maxtokens", "2000");
        try {
            maxTokens = Integer.parseInt(tokensStr);
        } catch (NumberFormatException e) {
            maxTokens = 2000;
        }
        
        String streamingStr = propertiesComponent.getValue("llm.parameter.streaming", "true");
        streamingEnabled = Boolean.parseBoolean(streamingStr);
    }

    private void loadPanelStates() {
        leftPanelVisible.set(propertiesComponent.getBoolean(PREF_LEFT_PANEL_VISIBLE, false));
    }

    private void savePanelStates() {
        propertiesComponent.setValue(PREF_LEFT_PANEL_VISIBLE, String.valueOf(leftPanelVisible.get()));

        if (leftSplitter != null) {
            propertiesComponent.setValue(PREF_LEFT_PANEL_WIDTH, String.valueOf(leftSplitter.getProportion()));
        }
    }

    private void initComponents() {
        // Create the 3-column layout using splitters
        createThreeColumnLayout();

        // Create bottom input panel
        JPanel bottomPanel = createBottomPanel();
        add(bottomPanel, BorderLayout.SOUTH);
    }

    private void createThreeColumnLayout() {
        // Create middle panel first (always visible) - now includes its own toolbar
        middlePanel = createMiddlePanel();

        // Create left panel (history) - with redesigned header
        leftPanel = createLeftPanel();

        // Create left splitter (left + middle) only — right panel removed (config moved to Planning tab)
        leftSplitter = new Splitter(false, 0.2f);
        leftSplitter.setFirstComponent(leftPanelVisible.get() ? leftPanel : null);
        leftSplitter.setSecondComponent(middlePanel);
        leftSplitter.setHonorComponentsMinimumSize(true);

        // Load saved left panel width
        String leftWidthStr = propertiesComponent.getValue(PREF_LEFT_PANEL_WIDTH, "0.2");
        try {
            float leftWidth = Float.parseFloat(leftWidthStr);
            leftSplitter.setProportion(leftWidth);
        } catch (NumberFormatException e) {
            leftSplitter.setProportion(0.2f);
        }

        add(leftSplitter, BorderLayout.CENTER);
    }

    private JPanel createLeftPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(JBUI.Borders.empty(5));
        panel.setPreferredSize(new Dimension(DEFAULT_PANEL_WIDTH, 0));
        panel.setMinimumSize(new Dimension(MIN_PANEL_WIDTH, 0));
        panel.setMaximumSize(new Dimension(MAX_PANEL_WIDTH, Integer.MAX_VALUE));

        // Single-line header with buttons only (no duplicate title)
        JPanel headerPanel = new JPanel(new BorderLayout());
        headerPanel.setBorder(JBUI.Borders.empty(0, 0, 5, 0));
        
        // Empty label on left to maintain spacing
        JLabel spacerLabel = new JLabel("");
        headerPanel.add(spacerLabel, BorderLayout.WEST);
        
        // Right side: Button panel
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 2, 0));
        buttonPanel.setOpaque(false);
        
        // New Conversation button
        leftNewButton = new JButton(AllIcons.General.Add);
        leftNewButton.setToolTipText("New Conversation");
        leftNewButton.setBorder(JBUI.Borders.empty(2));
        leftNewButton.addActionListener(e -> startNewConversation());
        
        // Refresh button
        leftRefreshButton = new JButton(AllIcons.Actions.Refresh);
        leftRefreshButton.setToolTipText("Refresh Conversations");
        leftRefreshButton.setBorder(JBUI.Borders.empty(2));
        leftRefreshButton.addActionListener(e -> refreshConversations());
        
        buttonPanel.add(leftNewButton);
        buttonPanel.add(leftRefreshButton);
        
        headerPanel.add(buttonPanel, BorderLayout.EAST);

        // Conversation panel (now without its own header)
        conversationPanel = new ConversationPanel(project);
        conversationPanel.setSelectionListener(new ConversationPanel.ConversationSelectionListener() {
            @Override
            public void onConversationSelected(ConversationManager.Conversation conversation) {
                loadConversationIntoChat(conversation);
            }

            @Override
            public void onNewConversation(String title) {
                startNewConversationWithTitle(title);
            }
        });

        panel.add(headerPanel, BorderLayout.NORTH);
        panel.add(conversationPanel, BorderLayout.CENTER);

        return panel;
    }

    /**
     * UPDATED: Middle panel toolbar - with different icons for toggle and settings
     */
    private JPanel createMiddlePanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(JBUI.Borders.empty(5));

        // Create toolbar for middle panel (without New button)
        JPanel toolbarPanel = createMiddleToolbar();
        panel.add(toolbarPanel, BorderLayout.NORTH);

        // Response area
        responseArea = new JTextPane();
        responseArea.setEditable(false);
        responseArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
        responseArea.setBorder(JBUI.Borders.empty(10));
        
        DefaultCaret caret = (DefaultCaret) responseArea.getCaret();
        caret.setUpdatePolicy(DefaultCaret.ALWAYS_UPDATE);

        responseScrollPane = new JBScrollPane(responseArea);
        responseScrollPane.setBorder(JBUI.Borders.empty());
        responseScrollPane.getVerticalScrollBar().setUnitIncrement(16);

        panel.add(responseScrollPane, BorderLayout.CENTER);

        return panel;
    }

    /**
     * UPDATED: Middle toolbar - with distinct icons for each button
     */
    private JPanel createMiddleToolbar() {
        JPanel toolbar = new JPanel(new BorderLayout());
        toolbar.setBorder(JBUI.Borders.empty(0, 0, 5, 0));

        // Left side toolbar buttons
        JPanel leftToolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        leftToolbar.setOpaque(false);

        // Panel toggle button (history only — config panel moved to Planning tab)
        JButton toggleLeftButton = new JButton(AllIcons.Actions.Preview);
        toggleLeftButton.setToolTipText("Toggle History Panel");
        toggleLeftButton.addActionListener(e -> toggleLeftPanel());

        leftToolbar.add(toggleLeftButton);
        leftToolbar.add(new JSeparator(SwingConstants.VERTICAL));

        // Chat action buttons
        // Settings button uses General.Settings (gear icon)
        settingsButton = new JButton(AllIcons.General.Settings);
        settingsButton.setToolTipText("Configure AI model and generation parameters");
        settingsButton.addActionListener(e -> showSettings());

        saveConvButton = new JButton(AllIcons.Actions.Menu_saveall);
        saveConvButton.setToolTipText("Save current conversation");
        saveConvButton.addActionListener(e -> saveConversation());

        exportButton = new JButton(AllIcons.ToolbarDecorator.Export);
        exportButton.setToolTipText("Export conversation to markdown");
        exportButton.addActionListener(e -> exportConversation());

        // Debug button — delegates to DebugIntegrationHelper / DebugToolbarAction
        debugButton = DebugIntegrationHelper.createDebugButton(project);

        // ===== NEW: DeepSeek session buttons =====
        newModuleButton = new JButton(AllIcons.Actions.AddList);
        newModuleButton.setToolTipText("Start new DeepSeek module");
        newModuleButton.addActionListener(e -> openDeepSeekSessionsTab());

        summarizeButton = new JButton(AllIcons.Actions.IntentionBulb);
        summarizeButton.setToolTipText("Generate summary for current conversation");
        summarizeButton.addActionListener(e -> generateSummary());

        recordDecisionButton = new JButton(AllIcons.Actions.EditSource);
        recordDecisionButton.setToolTipText("Record technical decision");
        recordDecisionButton.addActionListener(e -> recordDecision());
        // ===== END NEW =====

        leftToolbar.add(settingsButton);
        leftToolbar.add(saveConvButton);
        leftToolbar.add(exportButton);
        leftToolbar.add(debugButton);
        
        // ===== NEW: Add DeepSeek buttons =====
        leftToolbar.add(new JSeparator(SwingConstants.VERTICAL));
        leftToolbar.add(newModuleButton);
        leftToolbar.add(summarizeButton);
        leftToolbar.add(recordDecisionButton);
        // ===== END NEW =====

        // Right side status label
        JPanel rightToolbar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 0));
        rightToolbar.setOpaque(false);
        
        statusLabel = new JLabel("Ready");
        statusLabel.setForeground(Color.GRAY);
        rightToolbar.add(statusLabel);

        toolbar.add(leftToolbar, BorderLayout.WEST);
        toolbar.add(rightToolbar, BorderLayout.EAST);

        return toolbar;
    }

    // createRightPanel() removed — ProjectConfigPanel is now hosted in the Planning tab

    private JPanel createBottomPanel() {
        JPanel bottomPanel = new JPanel(new BorderLayout());
        bottomPanel.setBorder(JBUI.Borders.empty(5));

        // Input area
        JPanel inputPanel = createInputPanel();
        bottomPanel.add(inputPanel, BorderLayout.CENTER);

        return bottomPanel;
    }

    /**
     * UPDATED: Input panel with new checkbox defaults
     */
    private JPanel createInputPanel() {
        JPanel panel = new JPanel(new BorderLayout(5, 5));

        // Request input area
        requestInputArea = new JBTextArea();
        requestInputArea.setRows(3);
        requestInputArea.setLineWrap(true);
        requestInputArea.setWrapStyleWord(true);
        requestInputArea.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        requestInputArea.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(Color.GRAY),
            BorderFactory.createEmptyBorder(5, 5, 5, 5)
        ));

        // Ctrl+Enter to send
        requestInputArea.getInputMap().put(KeyStroke.getKeyStroke("control ENTER"), "send");
        requestInputArea.getActionMap().put("send", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                handleSendRequest();
            }
        });

        JScrollPane inputScrollPane = new JBScrollPane(requestInputArea);
        inputScrollPane.setPreferredSize(new Dimension(300, 70));

        // Options panel - UPDATED DEFAULTS
        JPanel optionsPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        
        // CHANGED: Default to false (unticked)
        includeProjectContextCheckbox = new JBCheckBox("Include project context", false);
        includeProjectContextCheckbox.setToolTipText("Include project configuration in the request");
        
        // CHANGED: Default to true (ticked)
        includeChatContextCheckbox = new JBCheckBox("Include chat context", true);
        includeChatContextCheckbox.setToolTipText("Include prior conversation history in the request");
        
        // Keep as true
        saveToHistoryCheckbox = new JBCheckBox("Save to history", true);
        saveToHistoryCheckbox.setToolTipText("Save this conversation to history");

        optionsPanel.add(includeProjectContextCheckbox);
        optionsPanel.add(includeChatContextCheckbox);
        optionsPanel.add(saveToHistoryCheckbox);

        // Button panel
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 0));
        
        clearButton = new JButton("Clear");
        clearButton.addActionListener(e -> clearResponse());
        
        sendButton = new JButton("Send (Ctrl+Enter)");
        sendButton.addActionListener(e -> handleSendRequest());

        buttonPanel.add(clearButton);
        buttonPanel.add(sendButton);

        // Combine
        JPanel controlsPanel = new JPanel(new BorderLayout());
        controlsPanel.add(optionsPanel, BorderLayout.WEST);
        controlsPanel.add(buttonPanel, BorderLayout.EAST);

        panel.add(inputScrollPane, BorderLayout.CENTER);
        panel.add(controlsPanel, BorderLayout.SOUTH);

        return panel;
    }

    /**
     * Refresh conversations list
     */
    private void refreshConversations() {
        if (conversationPanel != null) {
            conversationPanel.loadConversations();
            showStatus("Conversations refreshed", new Color(0, 128, 0));
        }
    }

    /**
     * Toggle left panel visibility
     */
    private void toggleLeftPanel() {
        leftPanelVisible.set(!leftPanelVisible.get());
        leftSplitter.setFirstComponent(leftPanelVisible.get() ? leftPanel : null);
        savePanelStates();
        revalidate();
        repaint();
        showStatus(leftPanelVisible.get() ? "History panel shown" : "History panel hidden", Color.GRAY);
    }

    /**
     * Toggle right panel visibility - removed (config panel moved to Planning tab)
     */
    // toggleRightPanel() removed

    /**
     * Load a conversation into the chat panel
     */
    private void loadConversationIntoChat(ConversationManager.Conversation conversation) {
        try {
            conversationManager.loadConversation(conversation.getId());
            
            StringBuilder content = new StringBuilder();
            content.append("=== Loaded Conversation: ").append(conversation.getTitle()).append(" ===\n\n");
            
            for (ConversationManager.Message msg : conversation.getMessages()) {
                String role = msg.getRole().substring(0, 1).toUpperCase() + msg.getRole().substring(1);
                content.append("[").append(role).append("]: ").append(msg.getContent()).append("\n\n");
                content.append("---\n\n");
            }
            
            setResponseText(content.toString());
            setConversationHistory(conversation);
            
            showStatus("Loaded: " + conversation.getTitle(), new Color(0, 128, 0));
        } catch (IOException ex) {
            showStatus("Failed to load conversation: " + ex.getMessage(), Color.RED);
        }
    }

    /**
     * Start a new conversation
     */
    private void startNewConversation() {
        int result = JOptionPane.showConfirmDialog(this,
                "Start a new conversation? Current conversation will be saved if 'Save to history' is enabled.",
                "New Conversation", JOptionPane.YES_NO_OPTION);
        
        if (result == JOptionPane.YES_OPTION) {
            if (saveToHistoryCheckbox.isSelected()) {
                try { 
                    conversationManager.saveConversation(); 
                } catch (Exception ex) { 
                    showStatus("Failed to save: " + ex.getMessage(), Color.RED); 
                }
            }
            conversationManager.startNewConversation();
            conversationHistory.setLength(0);
            clearResponse();
            showStatus("New conversation started", new Color(0, 128, 0));
            
            // Refresh conversation panel
            if (conversationPanel != null) {
                conversationPanel.loadConversations();
            }
        }
    }

    private void startNewConversationWithTitle(String title) {
        conversationManager.startNewConversation(title);
        conversationHistory.setLength(0);
        clearResponse();
        try {
            conversationManager.saveConversation();
        } catch (IOException ex) {
            showStatus("Failed to save: " + ex.getMessage(), Color.RED);
        }
        showStatus("New conversation started: " + title, new Color(0, 128, 0));
        
        // Refresh conversation panel
        if (conversationPanel != null) {
            conversationPanel.loadConversations();
        }
    }

    /**
     * Save conversation
     */
    private void saveConversation() {
        try {
            conversationManager.saveConversation();
            showStatus("Conversation saved", new Color(0, 128, 0));
            
            // Refresh conversation panel
            if (conversationPanel != null) {
                conversationPanel.loadConversations();
            }
        } catch (Exception ex) {
            showStatus("Failed to save: " + ex.getMessage(), Color.RED);
        }
    }

    /**
     * Export conversation
     */
    private void exportConversation() {
        ConversationManager.Conversation current = conversationManager.getCurrentConversation();
        if (current == null) {
            JOptionPane.showMessageDialog(this,
                "No active conversation to export",
                "Export", JOptionPane.WARNING_MESSAGE);
            return;
        }
        
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle("Export Conversation");
        fileChooser.setSelectedFile(new java.io.File(
            current.getTitle().replaceAll("[^a-zA-Z0-9.-]", "_") + ".md"));
        
        if (fileChooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            try {
                String markdown = conversationManager.exportToMarkdown(current);
                java.nio.file.Files.write(
                    fileChooser.getSelectedFile().toPath(),
                    markdown.getBytes()
                );
                showStatus("Conversation exported", new Color(0, 128, 0));
            } catch (Exception ex) {
                showStatus("Failed to export: " + ex.getMessage(), Color.RED);
            }
        }
    }

    /**
     * Show settings dialog
     */
    private void showSettings() {
        Window window = SwingUtilities.getWindowAncestor(this);
        LLMConfigDialog dialog = new LLMConfigDialog(window, project);
        dialog.setVisible(true);
        
        if (dialog.isOkPressed()) {
            temperature = dialog.getTemperature();
            maxTokens = dialog.getMaxTokens();
            streamingEnabled = dialog.isStreamingEnabled();
            showStatus("Settings updated", new Color(0, 128, 0));
        }
    }

    /**
     * Handle send request
     */
    private void handleSendRequest() {
        String requestText = requestInputArea.getText().trim();
        if (requestText.isEmpty()) {
            showStatus("Please enter a prompt", Color.ORANGE);
            return;
        }

        if (isGenerating) {
            Messages.showWarningDialog(project,
                    "Please wait for the current generation to complete.",
                    "Already Generating");
            return;
        }

        boolean includeProjectContext = includeProjectContextCheckbox.isSelected();
        boolean includeChatContext = includeChatContextCheckbox.isSelected();
        boolean saveHistory = saveToHistoryCheckbox.isSelected();

        // Save user message to conversation history
        if (saveHistory) {
            conversationManager.addUserMessage(requestText);
        }
        conversationHistory.append("User: ").append(requestText).append("\n\n");

        // Build prompt
        String finalPrompt = buildPrompt(requestText, includeProjectContext, includeChatContext);

        // Display user request
        appendUserRequest(requestText);
        requestInputArea.setText("");

        isGenerating = true;
        setControlsEnabled(false);
        fullResponse = new StringBuilder();

        // Send to LLM
        sendToLLM(finalPrompt, includeProjectContext);
    }

    /**
     * Build the prompt based on which checkboxes are ticked
     */
    private String buildPrompt(String requestText,
                                boolean includeProjectContext,
                                boolean includeChatContext) {
        if (includeProjectContext) {
            StringBuilder ctx = new StringBuilder();
            currentConfig = projectConfigPanel.getProjectConfig();
            ctx.append(currentConfig.getContextSummary());

            if (includeChatContext) {
                String priorTurns = conversationHistory.toString().trim();
                if (!priorTurns.isEmpty()) {
                    ctx.append("\n=== CONVERSATION HISTORY ===\n")
                            .append(priorTurns).append("\n");
                }
            }

            return ctx.toString() +
                    "\n\n=== REQUEST ===\n" +
                    "IMPORTANT: Generate ACTUAL CODE FILES, not instructions or explanations.\n" +
                    "For each file, use this format exactly:\n" +
                    "```filename: path/to/file.ext\n" +
                    "file content\n" +
                    "```\n\n" +
                    requestText +
                    "\n=== END REQUEST ===\n";

        } else if (includeChatContext) {
            String priorTurns = conversationHistory.toString().trim();
            if (!priorTurns.isEmpty()) {
                return "=== CONVERSATION HISTORY ===\n" + priorTurns + "\n\n" + requestText;
            }
            return requestText;

        } else {
            return requestText;
        }
    }

    /**
     * Send the prompt to the LLM service
     */
    private void sendToLLM(String prompt, boolean expectsCode) {
        try {
            LLMServiceFactory factory = new LLMServiceFactory(project);
            LLMService service = factory.getCurrentService();
            currentConfig = projectConfigPanel.getProjectConfig();

            LLMService.RequestConfig config = new LLMService.RequestConfig(
                    factory.getSelectedModel(service.getProvider()))
                    .temperature(temperature)
                    .maxTokens(maxTokens)
                    .stream(streamingEnabled);

            if (streamingEnabled) {
                service.generateStream(
                        prompt,
                        config,
                        chunk -> {
                            fullResponse.append(chunk);
                            appendText(chunk);
                        },
                        () -> SwingUtilities.invokeLater(() -> {
                            isGenerating = false;
                            setControlsEnabled(true);
                            requestInputArea.requestFocusInWindow();

                            if (saveToHistoryCheckbox.isSelected()) {
                                conversationManager.addAssistantMessage(fullResponse.toString());
                            }
                            conversationHistory.append("Assistant: ")
                                    .append(fullResponse.toString().trim())
                                    .append("\n\n");

                            if (expectsCode) {
                                processResponseForFiles();
                            }
                        }),
                        error -> SwingUtilities.invokeLater(() -> {
                            isGenerating = false;
                            setControlsEnabled(true);
                            showError(error);
                        })
                );
            } else {
                service.generate(
                        prompt,
                        config,
                        response -> SwingUtilities.invokeLater(() -> {
                            fullResponse = new StringBuilder(response);
                            setText(response);
                            isGenerating = false;
                            setControlsEnabled(true);
                            requestInputArea.requestFocusInWindow();

                            if (saveToHistoryCheckbox.isSelected()) {
                                conversationManager.addAssistantMessage(response);
                            }
                            conversationHistory.append("Assistant: ")
                                    .append(response.trim())
                                    .append("\n\n");

                            if (expectsCode) {
                                processResponseForFiles();
                            }
                        }),
                        error -> SwingUtilities.invokeLater(() -> {
                            isGenerating = false;
                            setControlsEnabled(true);
                            showError(error);
                        })
                );
            }
        } catch (Exception ex) {
            isGenerating = false;
            setControlsEnabled(true);
            showError(ex.getMessage());
        }
    }

    /**
     * Process response for files
     */
    private void processResponseForFiles() {
        String response = fullResponse.toString();
        if (response.trim().isEmpty()) return;

        try {
            List<EnhancedCodeExtractor.CodeFile> files =
                    EnhancedCodeExtractor.extractCodeFiles(response);

            if (files.isEmpty()) {
                appendText("\n--- No code files found in response ---\n");
                return;
            }

            appendText("\n--- Found Code Files ---\n");
            appendText("✅ Found " + files.size() + " file(s):\n");
            for (EnhancedCodeExtractor.CodeFile f : files) {
                appendText("  • " + f.getFilename() + " (" + f.getFileType() + ")\n");
            }

            String projectFolder = currentConfig != null ? currentConfig.getProjectFolder() : "";
            if (projectFolder == null || projectFolder.trim().isEmpty()) {
                appendText("\n\n⚠️  Cannot save files: No project folder configured\n");
                return;
            }

            int result = Messages.showYesNoDialog(
                    project,
                    "Found " + files.size() + " code file(s). Save to:\n" + projectFolder + "?",
                    "Save Generated Files",
                    Messages.getQuestionIcon()
            );

            if (result == Messages.YES) {
                saveFiles(files, projectFolder);
            } else {
                appendText("❌ Save cancelled by user.\n");
            }

        } catch (Exception ex) {
            appendText("\n\n❌ Error extracting files: " + ex.getMessage() + "\n");
        }
    }

    /**
     * Save files to disk
     */
    private void saveFiles(List<EnhancedCodeExtractor.CodeFile> files, String projectFolder) {
        int savedCount = 0;
        for (EnhancedCodeExtractor.CodeFile file : files) {
            try {
                Path filePath = Paths.get(projectFolder, file.getFilename());
                filePath.getParent().toFile().mkdirs();
                java.nio.file.Files.write(filePath, file.getContent().getBytes());
                savedCount++;
            } catch (IOException ex) {
                appendText("\n❌ Failed to save " + file.getFilename() + ": " + ex.getMessage() + "\n");
            }
        }

        if (savedCount > 0) {
            appendText("\n✅ Successfully created " + savedCount + " file(s) in:\n");
            appendText("   " + projectFolder + "\n");

            ApplicationManager.getApplication().invokeLater(() -> {
                try {
                    File folder = new File(projectFolder);
                    if (folder.exists()) {
                        ProjectUtil.openOrImport(folder.toPath(), project, false);
                    }
                } catch (Exception ex) {
                    logDebug("Could not refresh project: " + ex.getMessage());
                }
            });
        }
    }

    /**
     * Validate configuration
     */
    private boolean validateConfig(ProjectConfig config) {
        if (!config.isValid()) {
            Messages.showErrorDialog(project, config.getValidationError(), "Validation Error");
            return false;
        }
        return true;
    }

    /**
     * Set controls enabled state
     */
    private void setControlsEnabled(boolean enabled) {
        sendButton.setEnabled(enabled);
        clearButton.setEnabled(enabled);
        settingsButton.setEnabled(enabled);
        requestInputArea.setEnabled(enabled);
        if (enabled) showStatus("Ready", Color.GREEN);
        else showStatus("Processing...", Color.BLUE);
    }

    /**
     * Clear response
     */
    public void clearResponse() {
        SwingUtilities.invokeLater(() -> {
            responseArea.setText("");
            showStatus("Cleared", Color.GRAY);
        });
    }

    /**
     * Append text to response
     */
    private void appendText(String text) {
        SwingUtilities.invokeLater(() -> {
            try {
                StyledDocument doc = responseArea.getStyledDocument();
                SimpleAttributeSet attrs = new SimpleAttributeSet();
                StyleConstants.setFontSize(attrs, 12);
                StyleConstants.setBold(attrs, false);
                StyleConstants.setForeground(attrs, UIManager.getColor("TextArea.foreground"));
                int start = doc.getLength();
                doc.insertString(start, text, attrs);
                responseArea.setCaretPosition(doc.getLength());
            } catch (Exception ex) { /* ignore */ }
        });
    }

    /**
     * Append user request in blue
     */
    private void appendUserRequest(String text) {
        SwingUtilities.invokeLater(() -> {
            try {
                StyledDocument doc = responseArea.getStyledDocument();
                SimpleAttributeSet attrs = new SimpleAttributeSet();
                StyleConstants.setFontSize(attrs, 14);
                StyleConstants.setBold(attrs, true);
                StyleConstants.setForeground(attrs, new Color(30, 100, 200));
                int start = doc.getLength();
                String bubble = (start == 0) ? text + "\n\n" : "\n\n" + text + "\n\n";
                doc.insertString(start, bubble, attrs);
                responseArea.setCaretPosition(doc.getLength());
            } catch (Exception ex) { /* ignore */ }
        });
    }

    /**
     * Set text in response area
     */
    private void setText(String text) {
        SwingUtilities.invokeLater(() -> {
            responseArea.setText("");
            appendText(text);
        });
    }

    /**
     * Set response text (public version)
     */
    public void setResponseText(String text) {
        SwingUtilities.invokeLater(() -> {
            responseArea.setText(text);
            responseArea.setCaretPosition(0);
        });
    }

    /**
     * Set conversation history
     */
    public void setConversationHistory(ConversationManager.Conversation conversation) {
        conversationHistory.setLength(0);
        for (ConversationManager.Message msg : conversation.getMessages()) {
            String role = msg.getRole().substring(0, 1).toUpperCase() + msg.getRole().substring(1);
            conversationHistory.append(role).append(": ").append(msg.getContent()).append("\n\n");
        }
    }

    /**
     * Show error
     */
    private void showError(String error) {
        appendText("\n❌ Error: " + error + "\n");
        showStatus("Error: " + error, Color.RED);
        Messages.showErrorDialog(project, "Error:\n" + error, "Error");
    }

    /**
     * Show status
     */
    private void showStatus(String message, Color color) {
        SwingUtilities.invokeLater(() -> {
            statusLabel.setText(message);
            statusLabel.setForeground(color);
        });
    }

    /**
     * Set request input
     */
    public void setRequestInput(String text) {
        SwingUtilities.invokeLater(() -> {
            requestInputArea.setText(text);
            requestInputArea.setCaretPosition(0);
        });
    }

    /**
     * Get conversation manager
     */
    public ConversationManager getConversationManager() {
        return conversationManager;
    }
    
    /**
     * Set the ProjectConfigPanel reference (hosted in Planning tab, shared with this panel)
     */
    public void setProjectConfigPanel(ProjectConfigPanel configPanel) {
        this.projectConfigPanel = configPanel;
    }

    /**
     * Populate project configuration from Planning tab
     * (Delegates to the Planning tab's config panel via the shared reference)
     */
    public void populateProjectConfig(ProjectConfig config) {
        if (projectConfigPanel != null) {
            projectConfigPanel.populateFromConfig(config);
        }
    }

    /**
     * Get the project config panel reference
     */
    public ProjectConfigPanel getProjectConfigPanel() {
        return projectConfigPanel;
    }

    /**
     * Get response text
     */
    public String getResponseText() {
        return responseArea.getText();
    }

    /**
     * ===== NEW: DeepSeek helper methods =====
     */
    private void openDeepSeekSessionsTab() {
        // Switch to DeepSeek Sessions tab
        com.intellij.openapi.wm.ToolWindowManager.getInstance(project)
            .getToolWindow("AI Assistant")
            .getContentManager()
            .findContent("🧠 DeepSeek Sessions")
            .getComponent()
            .requestFocus();
    }

    private void generateSummary() {
        // Get current conversation
        String currentResponse = responseArea.getText();
        if (currentResponse.isEmpty()) {
            showStatus("No conversation to summarize", Color.ORANGE);
            return;
        }
        
        // Show dialog asking for module name
        String moduleName = JOptionPane.showInputDialog(
            this,
            "Enter module name for this summary:",
            "Generate Summary",
            JOptionPane.QUESTION_MESSAGE
        );
        
        if (moduleName == null || moduleName.trim().isEmpty()) {
            return;
        }
        
        // Create module and generate summary
        DeepSeekSessionManager manager = new DeepSeekSessionManager(project);
        
        DeepSeekModule module = manager.createModule(moduleName.trim(), "Created from AI Chat");
        
        // Update token count (rough estimate)
        int tokenEstimate = currentResponse.length() / 4;
        for (int i = 0; i < tokenEstimate / 100; i++) {
            module.addEstimatedTokens(100);
        }
        module.incrementMessageCount();
        manager.saveModule(module);
        
        // Generate summary
        manager.generateSummary(module.getId());
        
        showStatus("Summary generation started for module: " + moduleName, new Color(0, 128, 0));
        
        // Offer to switch to DeepSeek tab
        int result = JOptionPane.showConfirmDialog(
            this,
            "Summary generation started. Switch to DeepSeek Sessions tab to view?",
            "Summary Started",
            JOptionPane.YES_NO_OPTION
        );
        
        if (result == JOptionPane.YES_OPTION) {
            openDeepSeekSessionsTab();
        }
    }

    private void recordDecision() {
        // Get current conversation context
        String currentResponse = responseArea.getText();
        if (currentResponse.isEmpty()) {
            showStatus("No context for decision", Color.ORANGE);
            return;
        }
        
        // Get current module from DeepSeek manager
        DeepSeekSessionManager manager = new DeepSeekSessionManager(project);
        
        DeepSeekModule currentModule = manager.getCurrentModule();
        if (currentModule == null) {
            // No active module, ask to create one
            int result = JOptionPane.showConfirmDialog(
                this,
                "No active DeepSeek module. Create one now?",
                "Record Decision",
                JOptionPane.YES_NO_OPTION
            );
            
            if (result == JOptionPane.YES_OPTION) {
                String moduleName = JOptionPane.showInputDialog(
                    this,
                    "Enter module name:",
                    "Create Module",
                    JOptionPane.QUESTION_MESSAGE
                );
                
                if (moduleName != null && !moduleName.trim().isEmpty()) {
                    currentModule = manager.createModule(moduleName.trim(), "Created for decision recording");
                } else {
                    return;
                }
            } else {
                return;
            }
        }
        
        // Show decision dialog (simplified version)
        JTextField titleField = new JTextField();
        JTextArea decisionArea = new JTextArea(5, 40);
        decisionArea.setLineWrap(true);
        decisionArea.setWrapStyleWord(true);
        JTextArea rationaleArea = new JTextArea(3, 40);
        rationaleArea.setLineWrap(true);
        rationaleArea.setWrapStyleWord(true);
        
        JPanel panel = new JPanel(new BorderLayout(5, 5));
        
        JPanel fieldsPanel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.anchor = GridBagConstraints.WEST;
        gbc.insets = JBUI.insets(5);
        
        fieldsPanel.add(new JLabel("Title:"), gbc);
        gbc.gridy = 1;
        fieldsPanel.add(new JLabel("Decision:"), gbc);
        gbc.gridy = 2;
        fieldsPanel.add(new JLabel("Rationale:"), gbc);
        
        gbc.gridx = 1;
        gbc.gridy = 0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        fieldsPanel.add(titleField, gbc);
        
        gbc.gridy = 1;
        gbc.fill = GridBagConstraints.BOTH;
        gbc.weighty = 1.0;
        fieldsPanel.add(new JScrollPane(decisionArea), gbc);
        
        gbc.gridy = 2;
        gbc.weighty = 0.5;
        fieldsPanel.add(new JScrollPane(rationaleArea), gbc);
        
        panel.add(fieldsPanel, BorderLayout.CENTER);
        
        int result = JOptionPane.showConfirmDialog(
            this,
            panel,
            "Record Technical Decision",
            JOptionPane.OK_CANCEL_OPTION,
            JOptionPane.PLAIN_MESSAGE
        );
        
        if (result == JOptionPane.OK_OPTION) {
            String title = titleField.getText().trim();
            if (title.isEmpty()) {
                showStatus("Decision title cannot be empty", Color.RED);
                return;
            }
            
            DeepSeekDecision decision = new DeepSeekDecision(
                currentModule.getId(),
                title,
                decisionArea.getText().trim()
            );
            decision.setRationale(rationaleArea.getText().trim());
            decision.setMadeBy("User");
            
            manager.recordDecision(decision);
            showStatus("Decision recorded: " + title, new Color(0, 128, 0));
            
            // Offer to view decisions
            int viewResult = JOptionPane.showConfirmDialog(
                this,
                "Decision recorded. View in DeepSeek Sessions?",
                "Decision Recorded",
                JOptionPane.YES_NO_OPTION
            );
            
            if (viewResult == JOptionPane.YES_OPTION) {
                openDeepSeekSessionsTab();
            }
        }
    }
    // ===== END NEW =====

    /**
     * Debug logging
     */
    private void logDebug(String message) {
        if (DEBUG) System.out.println("[AIAssistantPanel DEBUG] " + message);
    }

    @Override
    public void dispose() {
        savePanelStates();
        logDebug("AIAssistantPanel disposed");
    }
}