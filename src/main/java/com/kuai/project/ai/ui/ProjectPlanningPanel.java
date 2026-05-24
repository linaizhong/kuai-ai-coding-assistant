package com.kuai.project.ai.ui;

import com.intellij.openapi.project.Project;
import com.intellij.ui.JBColor;
import com.intellij.ui.components.*;
import com.intellij.icons.AllIcons;
import com.kuai.project.ai.models.ProjectConfig;
import com.kuai.project.ai.services.ProjectPlanManager;
import com.kuai.project.ai.services.llm.LLMService;
import com.kuai.project.ai.services.llm.LLMServiceFactory;
import com.kuai.project.ai.debug.DebugAssistantService;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.text.*;
import java.awt.*;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Panel for interactive project planning using AI Q&A approach
 * Focus: Execution-oriented planning with AI asking clarifying questions
 */
public class ProjectPlanningPanel extends JPanel {
    
    private final Project project;
    private final ProjectPlanManager planManager;
    private final LLMServiceFactory serviceFactory;
    
    // UI Components
    private JTextPane conversationArea;
    private JBTextArea inputArea;
    private JButton sendButton;
    private JButton newPlanButton;
    private JButton savePlanButton;
    private JButton exportButton;
    private JButton generateProjectButton;
    private JButton toggleConfigButton;
    private JLabel statusLabel;
    private JComboBox<String> planTypeCombo;

    // Project Config panel (moved from AI Chat tab)
    private ProjectConfigPanel projectConfigPanel;
    private JSplitPane mainSplitPane;
    
    // State
    private ProjectPlanManager.ProjectPlan currentPlan;
    private boolean isGenerating = false;
    private List<QAPair> qaHistory;
    private PlanningPhase currentPhase;
    private StyledDocument styledDoc;
    private ProjectGenerationListener projectGenerationListener;
    
    // Styling
    private SimpleAttributeSet userStyle;
    private SimpleAttributeSet aiStyle;
    private SimpleAttributeSet systemStyle;
    private SimpleAttributeSet syncStyle;   // amber/orange — config-panel sync notifications
    
    /**
     * Listener for when user wants to generate a project from the plan
     */
    public interface ProjectGenerationListener {
        void onGenerateProject(ProjectConfig config, ProjectPlanManager.ProjectPlan plan);
    }
    
    private enum PlanningPhase {
        NOT_STARTED,
        PROJECT_BASICS,
        REQUIREMENTS,
        ARCHITECTURE,
        TECH_STACK,
        TIMELINE,
        RISKS,
        PLAN_GENERATION,
        COMPLETED
    }
    
    private static class QAPair {
        String question;
        String answer;
        
        QAPair(String question, String answer) {
            this.question = question;
            this.answer = answer;
        }
    }
    
    public ProjectPlanningPanel(Project project) {
        this.project = project;
        this.planManager = new ProjectPlanManager(project);
        this.serviceFactory = new LLMServiceFactory(project);
        this.qaHistory = new ArrayList<>();
        this.currentPhase = PlanningPhase.NOT_STARTED;
        
        setLayout(new BorderLayout());
        initStyles();
        initComponents();
    }
    
    private void initStyles() {
        // User input style - blue, 14pt, bold
        userStyle = new SimpleAttributeSet();
        StyleConstants.setForeground(userStyle, new Color(30, 100, 200));
        StyleConstants.setFontSize(userStyle, 14);
        StyleConstants.setBold(userStyle, true);
        
        // AI response style - default color, 12pt
        aiStyle = new SimpleAttributeSet();
        StyleConstants.setFontSize(aiStyle, 12);
        StyleConstants.setBold(aiStyle, false);
        
        // System message style - green, italic, 11pt
        systemStyle = new SimpleAttributeSet();
        StyleConstants.setForeground(systemStyle, new Color(0, 128, 0));
        StyleConstants.setFontSize(systemStyle, 11);
        StyleConstants.setItalic(systemStyle, true);

        // Sync notification style - amber/orange, italic, 11pt
        syncStyle = new SimpleAttributeSet();
        StyleConstants.setForeground(syncStyle, new Color(180, 100, 0));
        StyleConstants.setFontSize(syncStyle, 11);
        StyleConstants.setItalic(syncStyle, true);
    }
    
    private void initComponents() {
        // Top toolbar
        JPanel toolbarPanel = createToolbar();
        add(toolbarPanel, BorderLayout.NORTH);

        // Project Config panel (left of split)
        projectConfigPanel = new ProjectConfigPanel(project);

        // Direction 1: Config panel → Q&A conversation
        // When user edits any field in the left panel (on focus-lost / combo change),
        // update qaHistory with the new values and show a sync notice on screen.
        projectConfigPanel.addChangeListener(config -> onConfigPanelChanged(config));

        // Header for config panel
        JPanel configHeader = new JPanel(new BorderLayout());
        configHeader.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
        JLabel configTitle = new JLabel("⚙️ Project Config");
        configTitle.setFont(configTitle.getFont().deriveFont(Font.BOLD, 12f));
        configHeader.add(configTitle, BorderLayout.WEST);

        JPanel configWrapper = new JPanel(new BorderLayout());
        configWrapper.add(configHeader, BorderLayout.NORTH);
        configWrapper.add(projectConfigPanel, BorderLayout.CENTER);

        // Center: Conversation area
        conversationArea = new JTextPane();
        conversationArea.setEditable(false);
        conversationArea.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        conversationArea.setBorder(new EmptyBorder(10, 10, 10, 10));
        styledDoc = conversationArea.getStyledDocument();

        JBScrollPane scrollPane = new JBScrollPane(conversationArea);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());

        // Bottom: Input panel
        JPanel bottomPanel = createBottomPanel();

        // Combine conversation + bottom into a single panel for the lower split
        JPanel planningPanel = new JPanel(new BorderLayout());
        planningPanel.add(scrollPane, BorderLayout.CENTER);
        planningPanel.add(bottomPanel, BorderLayout.SOUTH);

        // Split pane: config on left, planning Q&A on right (side by side)
        mainSplitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, configWrapper, planningPanel);
        mainSplitPane.setDividerLocation(420);
        mainSplitPane.setResizeWeight(0.35);
        mainSplitPane.setContinuousLayout(true);
        mainSplitPane.setBorder(BorderFactory.createEmptyBorder());

        add(mainSplitPane, BorderLayout.CENTER);

        // Show welcome message
        showWelcomeMessage();
    }
    
    private JPanel createToolbar() {
        JPanel toolbar = new JPanel(new BorderLayout());
        toolbar.setBorder(new EmptyBorder(5, 10, 5, 10));
        
        // Left side - title and plan type
        JPanel leftPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        
        JLabel titleLabel = new JLabel("📋 Project Planning");
        titleLabel.setFont(titleLabel.getFont().deriveFont(Font.BOLD, 14f));
        leftPanel.add(titleLabel);
        
        leftPanel.add(new JLabel("Type:"));
        planTypeCombo = new JComboBox<>(new String[]{
            "REST API Backend",
            "Full-Stack Web App",
            "Mobile App",
            "Microservices",
            "Desktop Application",
            "Library/SDK",
            "Data Pipeline",
            "Custom Project"
        });
        leftPanel.add(planTypeCombo);
        
        // Right side - action buttons
        JPanel rightPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 0));

        toggleConfigButton = new JButton(AllIcons.General.ProjectStructure);
        toggleConfigButton.setToolTipText("Toggle Project Config Panel");
        toggleConfigButton.addActionListener(e -> toggleConfigPanel());
        rightPanel.add(toggleConfigButton);
        rightPanel.add(new JSeparator(SwingConstants.VERTICAL));

        newPlanButton = new JButton("New Plan");
        newPlanButton.addActionListener(e -> startNewPlan());
        
        savePlanButton = new JButton("Save");
        savePlanButton.setEnabled(false);
        savePlanButton.addActionListener(e -> savePlan());
        
        exportButton = new JButton("Export");
        exportButton.setEnabled(false);
        exportButton.addActionListener(e -> exportPlan());
        
        generateProjectButton = new JButton("Generate Project");
        generateProjectButton.setEnabled(false);
        generateProjectButton.setToolTipText("Create actual project from this plan");
        generateProjectButton.addActionListener(e -> generateProject());
        
        rightPanel.add(newPlanButton);
        rightPanel.add(savePlanButton);
        rightPanel.add(exportButton);
        rightPanel.add(new JSeparator(SwingConstants.VERTICAL));
        rightPanel.add(generateProjectButton);
        
        toolbar.add(leftPanel, BorderLayout.WEST);
        toolbar.add(rightPanel, BorderLayout.EAST);
        
        return toolbar;
    }
    
    private JPanel createBottomPanel() {
        JPanel panel = new JPanel(new BorderLayout(5, 5));
        panel.setBorder(new EmptyBorder(10, 10, 10, 10));
        
        // Status label
        statusLabel = new JLabel("Ready");
        statusLabel.setForeground(Color.GRAY);
        panel.add(statusLabel, BorderLayout.NORTH);
        
        // Input area
        inputArea = new JBTextArea();
        inputArea.setRows(3);
        inputArea.setLineWrap(true);
        inputArea.setWrapStyleWord(true);
        inputArea.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(Color.LIGHT_GRAY, 1),
            BorderFactory.createEmptyBorder(5, 5, 5, 5)
        ));
        
        // Ctrl+Enter to send
        inputArea.getInputMap().put(KeyStroke.getKeyStroke("control ENTER"), "send");
        inputArea.getActionMap().put("send", new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                handleUserInput();
            }
        });
        
        JBScrollPane inputScroll = new JBScrollPane(inputArea);
        inputScroll.setBorder(BorderFactory.createEmptyBorder());
        
        // Send button
        sendButton = new JButton("Send (Ctrl+Enter)");
        sendButton.addActionListener(e -> handleUserInput());
        
        JPanel inputPanel = new JPanel(new BorderLayout(5, 0));
        inputPanel.add(inputScroll, BorderLayout.CENTER);
        inputPanel.add(sendButton, BorderLayout.EAST);
        
        panel.add(inputPanel, BorderLayout.CENTER);
        
        return panel;
    }
    
    private void showWelcomeMessage() {
        appendSystemMessage("Welcome to Project Planning! 🎯\n\n");
        appendAIMessage(
            "I'm your AI project planning assistant. I'll help you plan your project by asking " +
            "clarifying questions about your requirements, architecture, and implementation approach.\n\n" +
            "Click 'New Plan' to start planning a new project, or select a saved plan from the toolbar."
        );
    }
    
    private void startNewPlan() {
        // Clear previous state
        qaHistory.clear();
        currentPhase = PlanningPhase.PROJECT_BASICS;
        conversationArea.setText("");
        inputArea.setText("");
        inputArea.setEnabled(true);
        sendButton.setEnabled(true);
        savePlanButton.setEnabled(false);
        exportButton.setEnabled(false);
        generateProjectButton.setEnabled(false);
        
        // Create new plan
        String projectType = (String) planTypeCombo.getSelectedItem();
        currentPlan = planManager.createNewPlan(projectType);
        
        appendSystemMessage("Starting new " + projectType + " planning session...\n\n");
        
        // Start with first question
        askNextQuestion();
    }
    
    private void askNextQuestion() {
        String question = generateNextQuestion();
        if (question != null) {
            appendAIMessage(question);
            setStatus("Waiting for your input...", Color.BLUE);
        } else {
            // All questions answered, generate plan
            generateFinalPlan();
        }
    }
    
    private String generateNextQuestion() {
        switch (currentPhase) {
            case PROJECT_BASICS:
                return "Let's start with the basics:\n\n" +
                       "1. What is the name of your project?\n" +
                       "2. Please describe the main purpose and goals of this project.\n" +
                       "3. Who are the intended users or target audience?";
                       
            case REQUIREMENTS:
                return "Now let's define the requirements:\n\n" +
                       "1. What are the key features this project must have? (List 3-5 main features)\n" +
                       "2. Are there any performance requirements? (e.g., number of users, response time)\n" +
                       "3. Any security or compliance requirements? (e.g., GDPR, authentication needs)";
                       
            case ARCHITECTURE:
                return "Let's talk about architecture:\n\n" +
                       "1. Do you prefer a monolithic or microservices architecture?\n" +
                       "2. What database type do you plan to use? (SQL like PostgreSQL/MySQL, or NoSQL like MongoDB)\n" +
                       "3. Do you need real-time features (WebSocket, SSE) or REST APIs are sufficient?";
                       
            case TECH_STACK:
                return "Now for the technology stack:\n\n" +
                       "1. Which programming language and framework? (e.g., Java/Spring Boot, Node.js/Express, Python/Django)\n" +
                       "2. Frontend technology? (if applicable: React, Vue, Angular, or server-side rendering)\n" +
                       "3. Any specific third-party services or APIs to integrate? (payment, email, cloud storage, etc.)";
                       
            case TIMELINE:
                return "Let's plan the timeline:\n\n" +
                       "1. What is your target timeline for completion? (e.g., 3 months, 6 months)\n" +
                       "2. How many developers will work on this project?\n" +
                       "3. Are there any hard deadlines or milestones?";
                       
            case RISKS:
                return "Finally, let's consider potential risks:\n\n" +
                       "1. What are your main concerns or uncertainties about this project?\n" +
                       "2. Any known technical challenges or constraints?\n" +
                       "3. What would you consider the biggest risk to project success?";
                       
            default:
                return null;
        }
    }
    
    private void handleUserInput() {
        String input = inputArea.getText().trim();
        if (input.isEmpty() || isGenerating) {
            return;
        }
        
        // Display user input
        appendUserMessage(input + "\n\n");
        
        // Save Q&A pair
        String question = getCurrentQuestion();
        qaHistory.add(new QAPair(question, input));
        
        // Clear input
        inputArea.setText("");
        
        // Move to next phase
        moveToNextPhase();

        // Direction 2: Q&A → config panel
        // After each answer, extract what we know so far and push it to the left panel.
        if (currentPlan != null && projectConfigPanel != null) {
            ProjectConfig extracted = extractProjectConfigFromPlan();
            projectConfigPanel.populateFromConfig(extracted);
        }

        // Ask next question or generate plan
        askNextQuestion();
    }
    
    private String getCurrentQuestion() {
        return generateNextQuestion();
    }
    
    private void moveToNextPhase() {
        switch (currentPhase) {
            case PROJECT_BASICS:
                currentPhase = PlanningPhase.REQUIREMENTS;
                break;
            case REQUIREMENTS:
                currentPhase = PlanningPhase.ARCHITECTURE;
                break;
            case ARCHITECTURE:
                currentPhase = PlanningPhase.TECH_STACK;
                break;
            case TECH_STACK:
                currentPhase = PlanningPhase.TIMELINE;
                break;
            case TIMELINE:
                currentPhase = PlanningPhase.RISKS;
                break;
            case RISKS:
                currentPhase = PlanningPhase.PLAN_GENERATION;
                break;
            case PLAN_GENERATION:
                currentPhase = PlanningPhase.COMPLETED;
                break;
        }
    }
    
    private void generateFinalPlan() {
        setStatus("Generating comprehensive project plan...", Color.ORANGE);
        inputArea.setEnabled(false);
        sendButton.setEnabled(false);
        isGenerating = true;
        
        appendSystemMessage("\n━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
        appendAIMessage("Based on your answers, I'm now generating a comprehensive project plan...\n\n");
        
        // Build comprehensive prompt from Q&A history
        StringBuilder prompt = new StringBuilder();
        prompt.append("You are a senior software architect and project manager. ");
        prompt.append("Create a comprehensive, execution-focused project plan based on the following Q&A session:\n\n");
        
        for (int i = 0; i < qaHistory.size(); i++) {
            QAPair qa = qaHistory.get(i);
            prompt.append("Q").append(i + 1).append(": ").append(qa.question).append("\n");
            prompt.append("A").append(i + 1).append(": ").append(qa.answer).append("\n\n");
        }
        
        prompt.append("\nGenerate a detailed project plan with these sections:\n\n");
        prompt.append("1. PROJECT OVERVIEW\n");
        prompt.append("   - Summary\n");
        prompt.append("   - Key Objectives\n\n");
        prompt.append("2. ARCHITECTURE DESIGN\n");
        prompt.append("   - High-level architecture\n");
        prompt.append("   - Component breakdown\n");
        prompt.append("   - Data flow\n\n");
        prompt.append("3. TECHNOLOGY STACK\n");
        prompt.append("   - Backend technologies with justification\n");
        prompt.append("   - Frontend technologies (if applicable)\n");
        prompt.append("   - Database and caching\n");
        prompt.append("   - Third-party services\n\n");
        prompt.append("4. DATABASE SCHEMA\n");
        prompt.append("   - Tables/collections\n");
        prompt.append("   - Relationships\n");
        prompt.append("   - Indexes\n\n");
        prompt.append("5. API DESIGN\n");
        prompt.append("   - REST endpoints (or GraphQL schema)\n");
        prompt.append("   - Request/response examples\n\n");
        prompt.append("6. IMPLEMENTATION ROADMAP\n");
        prompt.append("   - Phase 1: Setup & Infrastructure\n");
        prompt.append("   - Phase 2: Core Features\n");
        prompt.append("   - Phase 3: Additional Features\n");
        prompt.append("   - Phase 4: Testing & Deployment\n");
        prompt.append("   (Break each phase into specific tasks with estimated effort)\n\n");
        prompt.append("7. TASK BREAKDOWN\n");
        prompt.append("   - List all development tasks\n");
        prompt.append("   - Priority (High/Medium/Low)\n");
        prompt.append("   - Estimated hours/days\n");
        prompt.append("   - Dependencies\n\n");
        prompt.append("8. RISK ASSESSMENT\n");
        prompt.append("   - Identified risks\n");
        prompt.append("   - Mitigation strategies\n\n");
        prompt.append("9. SUCCESS CRITERIA\n");
        prompt.append("   - Definition of done\n");
        prompt.append("   - Key metrics\n\n");
        prompt.append("Format the plan in clear, structured markdown.\n");
        
        // Get LLM service and generate
        LLMService llmService = serviceFactory.getCurrentService();
        LLMService.RequestConfig config = new LLMService.RequestConfig(llmService.getDefaultModel())
            .temperature(0.7)
            .maxTokens(8192)
            .stream(true);
        StringBuilder planContent = new StringBuilder();
        
        try {
            llmService.generateStream(
                prompt.toString(),
                config,
                // onChunk
                chunk -> SwingUtilities.invokeLater(() -> {
                    appendAIText(chunk);
                    planContent.append(chunk);
                }),
                // onComplete
                () -> SwingUtilities.invokeLater(() -> {
                    isGenerating = false;
                    currentPlan.setPlanContent(planContent.toString());
                    currentPlan.setQaHistory(qaHistory);
                    
                    appendSystemMessage("\n\n━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
                    appendSystemMessage("✅ Project plan generated successfully!\n\n");
                    
                    setStatus("Plan completed! You can now save, export, or generate the project.", Color.GREEN);
                    savePlanButton.setEnabled(true);
                    exportButton.setEnabled(true);
                    generateProjectButton.setEnabled(true);
                    inputArea.setEnabled(true);
                    sendButton.setEnabled(true);
                    
                    // Auto-save
                    try {
                        planManager.savePlan(currentPlan);
                        appendSystemMessage("Plan auto-saved to " + currentPlan.getId() + "\n");
                    } catch (IOException ex) {
                        appendSystemMessage("Warning: Failed to auto-save plan: " + ex.getMessage() + "\n");
                    }
                }),
                // onError
                error -> SwingUtilities.invokeLater(() -> {
                    isGenerating = false;
                    appendSystemMessage("\n❌ Error generating plan: " + error + "\n");
                    setStatus("Error: " + error, Color.RED);
                    inputArea.setEnabled(true);
                    sendButton.setEnabled(true);
                })
            );
        } catch (Exception e) {
            isGenerating = false;
            appendSystemMessage("\n❌ Error: " + e.getMessage() + "\n");
            setStatus("Error: " + e.getMessage(), Color.RED);
            inputArea.setEnabled(true);
            sendButton.setEnabled(true);
        }
    }
    
    private void savePlan() {
        if (currentPlan == null) return;
        
        try {
            planManager.savePlan(currentPlan);
            setStatus("Plan saved successfully!", Color.GREEN);
            JOptionPane.showMessageDialog(this,
                "Plan saved to: " + currentPlan.getId(),
                "Success", JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException e) {
            setStatus("Failed to save plan", Color.RED);
            JOptionPane.showMessageDialog(this,
                "Failed to save plan: " + e.getMessage(),
                "Error", JOptionPane.ERROR_MESSAGE);
        }
    }
    
    private void exportPlan() {
        if (currentPlan == null) return;
        
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle("Export Project Plan");
        fileChooser.setSelectedFile(new java.io.File(
            currentPlan.getProjectName().replaceAll("[^a-zA-Z0-9.-]", "_") + "_plan.md"));
        
        if (fileChooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            try {
                planManager.exportPlan(currentPlan, fileChooser.getSelectedFile().getAbsolutePath());
                setStatus("Plan exported successfully!", Color.GREEN);
                JOptionPane.showMessageDialog(this,
                    "Plan exported to: " + fileChooser.getSelectedFile().getAbsolutePath(),
                    "Success", JOptionPane.INFORMATION_MESSAGE);
            } catch (IOException e) {
                setStatus("Failed to export plan", Color.RED);
                JOptionPane.showMessageDialog(this,
                    "Failed to export: " + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }
    
    private void generateProject() {
        if (currentPlan == null) return;
        
        // Extract project configuration from Q&A history
        ProjectConfig config = extractProjectConfigFromPlan();
        
        int result = JOptionPane.showConfirmDialog(this,
            String.format(
                "Generate project with this configuration?\n\n" +
                "Name: %s\n" +
                "Type: %s\n" +
                "Description: %s\n\n" +
                "This will switch to the AI Chat tab and populate the project configuration.",
                config.getProjectName(),
                currentPlan.getProjectType(),
                config.getDescription()
            ),
            "Generate Project",
            JOptionPane.YES_NO_OPTION,
            JOptionPane.QUESTION_MESSAGE);
        
        if (result == JOptionPane.YES_OPTION) {
            if (projectGenerationListener != null) {
                projectGenerationListener.onGenerateProject(config, currentPlan);
            } else {
                // Fallback if no listener set
                String configSummary = String.format(
                    "Project Configuration:\n\n" +
                    "Name: %s\n" +
                    "Type: %s\n" +
                    "Description: %s\n" +
                    "Framework: %s\n" +
                    "Database: %s\n\n" +
                    "Configuration extracted successfully.\n" +
                    "Integration with project creation will be available soon.",
                    config.getProjectName(),
                    config.getProjectType(),
                    config.getDescription(),
                    config.getFramework() != null ? config.getFramework() : "Not specified",
                    config.getDatabase() != null ? config.getDatabase() : "Not specified"
                );
                
                JOptionPane.showMessageDialog(this,
                    configSummary,
                    "Project Configuration",
                    JOptionPane.INFORMATION_MESSAGE);
            }

            // Enable debug monitoring now that project generation is underway
            onProjectGenerated();
        }
    }
    
    /**
     * Set listener for project generation events
     */
    public void setProjectGenerationListener(ProjectGenerationListener listener) {
        this.projectGenerationListener = listener;
    }

    /**
     * Called after the user confirms project generation.
     * Enables DebugAssistantService monitoring so compilation errors are
     * automatically detected as soon as the generated project is built.
     */
    private void onProjectGenerated() {
        DebugAssistantService debugService = project.getService(DebugAssistantService.class);
        if (debugService != null) {
            debugService.setEnabled(true);

            JOptionPane.showMessageDialog(this,
                "Project generated successfully!\n\n" +
                "Debug Assistant is now monitoring for errors.\n" +
                "Any compilation errors will be automatically detected.",
                "Debug Monitoring Enabled",
                JOptionPane.INFORMATION_MESSAGE);
        }
    }

    /**
     * Called when the user edits any field in the left ProjectConfigPanel (focus-lost / combo change).
     * Updates qaHistory to reflect the new values and shows a sync notice in the conversation.
     */
    private void onConfigPanelChanged(ProjectConfig config) {
        // Only sync if a planning session is active
        if (currentPlan == null || qaHistory == null) return;

        // Build a human-readable summary of what changed
        StringBuilder changes = new StringBuilder();
        if (config.getProjectName() != null && !config.getProjectName().isEmpty()) {
            changes.append("  • Name: ").append(config.getProjectName()).append("\n");
        }
        if (config.getDescription() != null && !config.getDescription().isEmpty()) {
            changes.append("  • Description: ").append(config.getDescription()).append("\n");
        }
        if (config.getFramework() != null && !config.getFramework().isEmpty()) {
            changes.append("  • Framework: ").append(config.getFramework()).append("\n");
        }
        if (config.getFrontend() != null && !config.getFrontend().isEmpty()
                && !config.getFrontend().startsWith("None")) {
            changes.append("  • Frontend: ").append(config.getFrontend()).append("\n");
        }
        if (config.getDatabase() != null && !config.getDatabase().isEmpty()
                && !config.getDatabase().equals("None")) {
            changes.append("  • Database: ").append(config.getDatabase()).append("\n");
        }
        if (config.getApiStyle() != null && !config.getApiStyle().isEmpty()) {
            changes.append("  • API Style: ").append(config.getApiStyle()).append("\n");
        }
        if (config.getSecurity() != null && !config.getSecurity().isEmpty()
                && !config.getSecurity().equals("None")) {
            changes.append("  • Security: ").append(config.getSecurity()).append("\n");
        }
        if (config.getProjectType() != null && !config.getProjectType().isEmpty()) {
            changes.append("  • Project Type: ").append(config.getProjectType()).append("\n");
        }

        // Update the most relevant existing Q&A entry that relates to the changed fields,
        // or add a synthetic "config override" entry so the final plan prompt reflects it.
        boolean found = false;
        for (QAPair qa : qaHistory) {
            if (qa.question != null && qa.question.toLowerCase().contains("name")) {
                if (config.getProjectName() != null && !config.getProjectName().isEmpty()) {
                    qa.answer = mergeConfigIntoAnswer(qa.answer, "name", config.getProjectName());
                    found = true;
                }
            }
        }
        // Always store/update a special synthetic entry that captures the full config override
        boolean hasOverride = false;
        for (QAPair qa : qaHistory) {
            if ("[Config Panel Override]".equals(qa.question)) {
                qa.answer = buildConfigOverrideSummary(config);
                hasOverride = true;
                break;
            }
        }
        if (!hasOverride) {
            qaHistory.add(new QAPair("[Config Panel Override]", buildConfigOverrideSummary(config)));
        }

        // Show sync notification in the conversation area (on EDT)
        if (changes.length() > 0) {
            String notice = "⟳ Config panel updated — planning context synced:\n" + changes + "\n";
            SwingUtilities.invokeLater(() -> appendSyncMessage(notice));
        }
    }

    /**
     * Merges a specific config value into an existing Q&A answer string.
     * Replaces the first line that looks like it contains the field, or appends it.
     */
    private String mergeConfigIntoAnswer(String originalAnswer, String fieldHint, String newValue) {
        String[] lines = originalAnswer.split("\n");
        StringBuilder result = new StringBuilder();
        boolean replaced = false;
        for (String line : lines) {
            if (!replaced && line.toLowerCase().contains(fieldHint.toLowerCase())) {
                result.append(line).append(" [updated: ").append(newValue).append("]");
                replaced = true;
            } else {
                result.append(line);
            }
            result.append("\n");
        }
        if (!replaced) {
            result.append(fieldHint).append(": ").append(newValue).append("\n");
        }
        return result.toString().trim();
    }

    /**
     * Builds a compact summary string from a ProjectConfig for the override Q&A entry.
     */
    private String buildConfigOverrideSummary(ProjectConfig config) {
        StringBuilder sb = new StringBuilder();
        sb.append("Project name: ").append(nullSafe(config.getProjectName())).append("\n");
        sb.append("Description: ").append(nullSafe(config.getDescription())).append("\n");
        sb.append("Project type: ").append(nullSafe(config.getProjectType())).append("\n");
        sb.append("Framework: ").append(nullSafe(config.getFramework())).append("\n");
        sb.append("Frontend: ").append(nullSafe(config.getFrontend())).append("\n");
        sb.append("Database: ").append(nullSafe(config.getDatabase())).append("\n");
        sb.append("API style: ").append(nullSafe(config.getApiStyle())).append("\n");
        sb.append("Security: ").append(nullSafe(config.getSecurity())).append("\n");
        sb.append("Java version: ").append(nullSafe(config.getJavaVersion())).append("\n");
        sb.append("Build tool: ").append(nullSafe(config.getBuildTool())).append("\n");
        sb.append("Docker: ").append(config.isIncludeDocker()).append("\n");
        sb.append("Kubernetes: ").append(config.isIncludeKubernetes()).append("\n");
        sb.append("Swagger: ").append(config.isIncludeSwagger()).append("\n");
        sb.append("Tests: ").append(config.isIncludeTests()).append("\n");
        return sb.toString();
    }

    private String nullSafe(String value) {
        return value != null ? value : "";
    }

    /**
     * Toggle the Project Config panel visibility (left side of horizontal split)
     */
    private void toggleConfigPanel() {
        if (mainSplitPane == null) return;
        Component left = mainSplitPane.getLeftComponent();
        if (left != null && left.isVisible()) {
            left.setVisible(false);
            mainSplitPane.setDividerSize(0);
        } else if (left != null) {
            left.setVisible(true);
            mainSplitPane.setDividerSize(new JSplitPane().getDividerSize());
            mainSplitPane.setDividerLocation(420);
        }
        mainSplitPane.revalidate();
        mainSplitPane.repaint();
    }

    /**
     * Get the embedded ProjectConfigPanel (used by AIAssistantPanel for prompt building)
     */
    public ProjectConfigPanel getProjectConfigPanel() {
        return projectConfigPanel;
    }

    /**
     * Populate the embedded ProjectConfigPanel from a ProjectConfig object
     */
    public void populateProjectConfig(ProjectConfig config) {
        if (projectConfigPanel != null) {
            projectConfigPanel.populateFromConfig(config);
            // Ensure config panel is visible (left side)
            Component left = mainSplitPane.getLeftComponent();
            if (left != null && !left.isVisible()) {
                toggleConfigPanel();
            }
        }
    }
    
    /**
     * Extract ProjectConfig from the plan's Q&A history
     */
    private ProjectConfig extractProjectConfigFromPlan() {
        ProjectConfig config = new ProjectConfig();
        
        // Extract from Q&A history
        for (int i = 0; i < qaHistory.size(); i++) {
            QAPair qa = qaHistory.get(i);
            String answer = qa.answer.toLowerCase();
            
            // Phase 1: Project Basics
            if (i == 0) {
                // Extract project name from first answer (usually contains name)
                String[] lines = qa.answer.split("\n");
                for (String line : lines) {
                    line = line.trim();
                    // Look for name patterns: "1. ProjectName" or "Name: ProjectName"
                    if (line.matches("^1\\..*") || line.toLowerCase().startsWith("name:")) {
                        String name = line.replaceAll("^1\\.", "")
                                         .replaceAll("(?i)name:", "")
                                         .trim();
                        if (!name.isEmpty() && name.length() < 100) {
                            config.setProjectName(name);
                            currentPlan.setProjectName(name);
                            break;
                        }
                    }
                }
                
                // Extract description (look for "purpose" or "goal")
                for (String line : lines) {
                    line = line.trim();
                    if (line.matches("^2\\..*") || line.toLowerCase().contains("purpose")) {
                        String desc = line.replaceAll("^2\\.", "")
                                         .replaceAll("(?i)purpose:", "")
                                         .trim();
                        if (!desc.isEmpty()) {
                            config.setDescription(desc);
                            break;
                        }
                    }
                }
            }
            
            // Phase 3: Architecture - extract database type
            if (i == 2) {
                if (answer.contains("postgresql") || answer.contains("postgres")) {
                    config.setDatabase("PostgreSQL");
                } else if (answer.contains("mysql")) {
                    config.setDatabase("MySQL");
                } else if (answer.contains("mongodb") || answer.contains("mongo")) {
                    config.setDatabase("MongoDB");
                } else if (answer.contains("redis")) {
                    config.setDatabase("Redis");
                }
            }
            
            // Phase 4: Tech Stack - extract framework
            if (i == 3) {
                if (answer.contains("spring boot") || answer.contains("spring")) {
                    config.setFramework("Spring Boot");
                } else if (answer.contains("node") || answer.contains("express")) {
                    config.setFramework("Node.js/Express");
                } else if (answer.contains("django")) {
                    config.setFramework("Django");
                } else if (answer.contains("react")) {
                    config.setFrontend("React");
                } else if (answer.contains("vue")) {
                    config.setFrontend("Vue");
                } else if (answer.contains("angular")) {
                    config.setFrontend("Angular");
                }
            }
        }
        
        // Set project type from plan
        config.setProjectType(currentPlan.getProjectType());
        
        // Set defaults if not extracted
        if (config.getProjectName() == null || config.getProjectName().isEmpty()) {
            config.setProjectName("AI Generated Project");
        }
        if (config.getDescription() == null || config.getDescription().isEmpty()) {
            config.setDescription("Project created from AI planning session");
        }
        
        return config;
    }
    
    // UI Helper methods
    private void appendUserMessage(String message) {
        appendStyledText(message, userStyle);
    }
    
    private void appendAIMessage(String message) {
        appendStyledText(message + "\n\n", aiStyle);
    }
    
    private void appendAIText(String text) {
        appendStyledText(text, aiStyle);
    }
    
    private void appendSystemMessage(String message) {
        appendStyledText(message, systemStyle);
    }

    /** Appends a config-sync notification in amber/orange italic style. */
    private void appendSyncMessage(String message) {
        appendStyledText(message, syncStyle);
    }
    
    private void appendStyledText(String text, AttributeSet style) {
        try {
            styledDoc.insertString(styledDoc.getLength(), text, style);
            conversationArea.setCaretPosition(styledDoc.getLength());
        } catch (BadLocationException e) {
            e.printStackTrace();
        }
    }
    
    private void setStatus(String message, Color color) {
        statusLabel.setText(message);
        statusLabel.setForeground(color);
    }
}