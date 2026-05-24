package com.kuai.project.ai.ui.skills;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.fileEditor.FileEditorManager;
import com.intellij.openapi.project.Project;
import com.intellij.psi.PsiDocumentManager;
import com.intellij.psi.PsiFile;
import com.intellij.ui.JBSplitter;
import com.intellij.ui.components.JBList;
import com.intellij.ui.components.JBScrollPane;
import com.intellij.ui.components.JBTextField;
import com.intellij.ui.components.JBTabbedPane;
import com.kuai.project.ai.services.llm.StreamController;
import com.kuai.project.ai.skills.*;
import com.kuai.project.ai.skills.external.ExternalActionManager;
import com.kuai.project.ai.ui.LLMConfigDialog;
import org.jetbrains.annotations.NotNull;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Main panel for the Skills tab in the AI Assistant tool window
 */
public class SkillsTabPanel extends JPanel {
    
    private final Project project;
    private final SkillManager skillManager;
    private final ExternalActionManager externalActionManager;
    private SkillContext currentContext;
    private SkillExecutionListener executionListener;
    
    // UI Components
    private JTextField searchField;
    private JList<SkillManager.SkillMetadata> skillList;
    private DefaultListModel<SkillManager.SkillMetadata> listModel;
    private JPanel detailPanel;
    private JTextArea descriptionArea;
    private JPanel parametersPanel;
    private JButton executeButton;
    private JLabel contextStatusLabel;
    private JButton refreshContextButton;
    private JButton settingsButton;
    private JButton reloadSkillsButton;
    private JButton configToolsButton;
    private Map<String, JComponent> parameterInputs = new HashMap<>();
    
    // Recently used skills
    private DefaultListModel<SkillManager.SkillMetadata> recentListModel;
    private JList<SkillManager.SkillMetadata> recentList;
    
    private Timer contextTimer;
    
    public interface SkillExecutionListener {
        void onSkillExecuted(SkillResult result);
    }
    
    public SkillsTabPanel(Project project) {
        this.project = project;
        this.skillManager = project.getService(SkillManager.class);
        this.externalActionManager = new ExternalActionManager(project);
        this.currentContext = buildCurrentContext();
        
        setLayout(new BorderLayout());
        initComponents();
        loadSkills();
        startContextUpdater();
        
        // Listen for skill reloads
        skillManager.addReloadListener(this::onSkillsReloaded);
    }
    
    private void initComponents() {
        // Create main split pane
        JBSplitter mainSplitter = new JBSplitter(false, 0.25f);
        
        // Left panel - Categories and lists
        JPanel leftPanel = createLeftPanel();
        
        // Right panel - Skill details and execution
        JPanel rightPanel = createRightPanel();
        
        mainSplitter.setFirstComponent(leftPanel);
        mainSplitter.setSecondComponent(rightPanel);
        
        add(mainSplitter, BorderLayout.CENTER);
        
        // Bottom status bar
        add(createStatusBar(), BorderLayout.SOUTH);
    }
    
    private JPanel createLeftPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(new EmptyBorder(5, 5, 5, 5));
        
        // Search and refresh panel
        JPanel topPanel = new JPanel(new BorderLayout(5, 0));
        
        searchField = new JBTextField();
        searchField.putClientProperty("JTextField.placeholderText", "Search skills...");
        searchField.addActionListener(e -> searchSkills());
        
        reloadSkillsButton = new JButton("⟳");
        reloadSkillsButton.setToolTipText("Reload skills from .ai-skills folder");
        reloadSkillsButton.addActionListener(e -> reloadSkills());
        
        topPanel.add(searchField, BorderLayout.CENTER);
        topPanel.add(reloadSkillsButton, BorderLayout.EAST);
        
        // Tabbed pane for All Skills and Recent
        JBTabbedPane tabbedPane = new JBTabbedPane();
        
        // All Skills tab
        JPanel allSkillsPanel = new JPanel(new BorderLayout());
        
        // Category filter combo
        JComboBox<SkillCategory> categoryFilter = new JComboBox<>(SkillCategory.values());
        categoryFilter.insertItemAt(null, 0);
        categoryFilter.setSelectedIndex(0);
        categoryFilter.addActionListener(e -> filterByCategory((SkillCategory) categoryFilter.getSelectedItem()));
        
        JPanel filterPanel = new JPanel(new BorderLayout());
        filterPanel.add(new JLabel("Category:"), BorderLayout.WEST);
        filterPanel.add(categoryFilter, BorderLayout.CENTER);
        filterPanel.setBorder(new EmptyBorder(0, 0, 5, 0));
        
        // Skill list
        listModel = new DefaultListModel<>();
        skillList = new JBList<>(listModel);
        skillList.setCellRenderer(new SkillListCellRenderer());
        skillList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                showSkillDetails(skillList.getSelectedValue());
            }
        });
        
        JBScrollPane listScroll = new JBScrollPane(skillList);
        listScroll.setBorder(BorderFactory.createEmptyBorder());
        
        allSkillsPanel.add(filterPanel, BorderLayout.NORTH);
        allSkillsPanel.add(listScroll, BorderLayout.CENTER);
        
        // Recent Skills tab
        JPanel recentPanel = new JPanel(new BorderLayout());
        recentListModel = new DefaultListModel<>();
        recentList = new JBList<>(recentListModel);
        recentList.setCellRenderer(new SkillListCellRenderer());
        recentList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                showSkillDetails(recentList.getSelectedValue());
            }
        });
        
        JBScrollPane recentScroll = new JBScrollPane(recentList);
        recentScroll.setBorder(BorderFactory.createEmptyBorder());
        recentPanel.add(recentScroll, BorderLayout.CENTER);
        
        tabbedPane.addTab("All Skills", allSkillsPanel);
        tabbedPane.addTab("Recent", recentPanel);
        
        panel.add(topPanel, BorderLayout.NORTH);
        panel.add(tabbedPane, BorderLayout.CENTER);
        
        return panel;
    }
    
    private JPanel createRightPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(new EmptyBorder(5, 5, 5, 5));
        
        // Top button panel
        JPanel topButtonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 0));
        
        configToolsButton = new JButton("🔧 Tools");
        configToolsButton.setToolTipText("Configure external tools (Git, Maven, Docker, etc.)");
        configToolsButton.addActionListener(e -> showExternalToolsConfig());
        
        topButtonPanel.add(configToolsButton);
        
        // Context info panel
        JPanel contextPanel = createContextPanel();
        
        // Skill details panel
        JPanel skillDetailsPanel = new JPanel(new BorderLayout());
        skillDetailsPanel.setBorder(BorderFactory.createCompoundBorder(
            new EmptyBorder(5, 0, 5, 0),
            BorderFactory.createTitledBorder("Skill Details")
        ));
        
        // Description area
        descriptionArea = new JTextArea();
        descriptionArea.setEditable(false);
        descriptionArea.setLineWrap(true);
        descriptionArea.setWrapStyleWord(true);
        descriptionArea.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        descriptionArea.setBorder(new EmptyBorder(5, 5, 5, 5));
        
        JBScrollPane descScroll = new JBScrollPane(descriptionArea);
        descScroll.setPreferredSize(new Dimension(300, 100));
        
        // Parameters panel
        parametersPanel = new JPanel();
        parametersPanel.setLayout(new BoxLayout(parametersPanel, BoxLayout.Y_AXIS));
        parametersPanel.setBorder(BorderFactory.createTitledBorder("Parameters"));
        
        JBScrollPane paramsScroll = new JBScrollPane(parametersPanel);
        paramsScroll.setPreferredSize(new Dimension(300, 200));
        
        skillDetailsPanel.add(descScroll, BorderLayout.NORTH);
        skillDetailsPanel.add(paramsScroll, BorderLayout.CENTER);
        
        // Execute button
        executeButton = new JButton("Execute Skill");
        executeButton.setEnabled(false);
        executeButton.addActionListener(e -> executeSelectedSkill());
        
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttonPanel.add(executeButton);
        
        // Assemble right panel
        JPanel northPanel = new JPanel(new BorderLayout());
        northPanel.add(topButtonPanel, BorderLayout.NORTH);
        northPanel.add(contextPanel, BorderLayout.CENTER);
        
        panel.add(northPanel, BorderLayout.NORTH);
        panel.add(skillDetailsPanel, BorderLayout.CENTER);
        panel.add(buttonPanel, BorderLayout.SOUTH);
        
        return panel;
    }
    
    private JPanel createContextPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createCompoundBorder(
            new EmptyBorder(0, 0, 5, 0),
            BorderFactory.createTitledBorder("Current Context")
        ));
        
        contextStatusLabel = new JLabel();
        contextStatusLabel.setBorder(new EmptyBorder(5, 5, 5, 5));
        
        refreshContextButton = new JButton("Refresh");
        refreshContextButton.addActionListener(e -> refreshContext());
        
        settingsButton = new JButton("⚙️");
        settingsButton.setToolTipText("Configure AI Settings");
        settingsButton.addActionListener(e -> showSettings());
        
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 2, 0));
        buttonPanel.add(refreshContextButton);
        buttonPanel.add(settingsButton);
        
        panel.add(contextStatusLabel, BorderLayout.CENTER);
        panel.add(buttonPanel, BorderLayout.EAST);
        
        updateContextStatus();
        
        return panel;
    }
    
    private JPanel createStatusBar() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, Color.GRAY),
            new EmptyBorder(2, 5, 2, 5)
        ));
        
        JLabel statusLabel = new JLabel("Ready");
        statusLabel.setForeground(Color.GRAY);
        
        JLabel toolsStatus = new JLabel();
        updateToolsStatus(toolsStatus);
        
        panel.add(statusLabel, BorderLayout.WEST);
        panel.add(toolsStatus, BorderLayout.EAST);
        
        return panel;
    }
    
    private void updateToolsStatus(JLabel label) {
        int availableTools = 0;
        int totalTools = externalActionManager.getAllTools().size();
        
        for (String toolName : externalActionManager.getAllTools().keySet()) {
            if (externalActionManager.isToolAvailable(toolName)) {
                availableTools++;
            }
        }
        
        label.setText(String.format("🔧 Tools: %d/%d available", availableTools, totalTools));
        label.setForeground(availableTools == totalTools ? new Color(0, 128, 0) : Color.ORANGE);
    }
    
    private void updateContextStatus() {
        if (currentContext != null && currentContext.getSelectedText() != null) {
            contextStatusLabel.setText("✓ Code selected - Skills available");
            contextStatusLabel.setForeground(new Color(0, 128, 0));
        } else {
            contextStatusLabel.setText("ℹ Select code in editor to see applicable skills");
            contextStatusLabel.setForeground(Color.GRAY);
        }
    }
    
    private void loadSkills() {
        listModel.clear();
        for (SkillManager.SkillMetadata meta : skillManager.getAllSkillMetadata()) {
            listModel.addElement(meta);
        }
    }
    
    private void searchSkills() {
        String query = searchField.getText().trim();
        if (query.isEmpty()) {
            loadSkills();
            return;
        }
        
        listModel.clear();
        for (SkillManager.SkillMetadata meta : skillManager.searchSkills(query)) {
            listModel.addElement(meta);
        }
    }
    
    private void filterByCategory(SkillCategory category) {
        if (category == null) {
            loadSkills();
            return;
        }
        
        listModel.clear();
        for (SkillManager.SkillMetadata meta : skillManager.getSkillsByCategory(category)) {
            listModel.addElement(meta);
        }
    }
    
    private void showSkillDetails(SkillManager.SkillMetadata meta) {
        if (meta == null) {
            descriptionArea.setText("");
            parametersPanel.removeAll();
            executeButton.setEnabled(false);
            parameterInputs.clear();
            revalidate();
            repaint();
            return;
        }
        
        descriptionArea.setText(
            meta.getDescription() + "\n\n" +
            "Category: " + meta.getCategory().getDisplayName() + "\n" +
            "Complexity: " + meta.getComplexity() + "\n" +
            "Tags: " + String.join(", ", meta.getTags())
        );
        descriptionArea.setCaretPosition(0);
        
        // Load full skill to get parameters
        Skill skill = skillManager.loadSkill(meta.getId());
        if (skill != null) {
            buildParameterUI(skill);
            executeButton.setEnabled(true);
        } else {
            parametersPanel.removeAll();
            executeButton.setEnabled(false);
        }
        
        revalidate();
        repaint();
    }
    
    private void buildParameterUI(Skill skill) {
        parametersPanel.removeAll();
        parameterInputs.clear();
        
        if (skill.getRequiredParameters().isEmpty()) {
            JLabel noParamsLabel = new JLabel("No parameters required");
            noParamsLabel.setBorder(new EmptyBorder(10, 10, 10, 10));
            noParamsLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
            parametersPanel.add(noParamsLabel);
        } else {
            for (SkillParameter param : skill.getRequiredParameters()) {
                JPanel paramPanel = new JPanel(new BorderLayout(5, 5));
                paramPanel.setBorder(new EmptyBorder(5, 10, 5, 10));
                paramPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
                paramPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
                
                JLabel label = new JLabel(param.getDisplayName() + ":");
                label.setPreferredSize(new Dimension(120, 25));
                
                JComponent input = createParameterInput(param);
                parameterInputs.put(param.getName(), input);
                
                paramPanel.add(label, BorderLayout.WEST);
                paramPanel.add(input, BorderLayout.CENTER);
                
                // Add tooltip
                input.setToolTipText(param.getDescription());
                
                parametersPanel.add(paramPanel);
            }
        }
    }

    private JComponent createParameterInput(SkillParameter param) {
        switch (param.getType()) {
            case BOOLEAN:
                JCheckBox checkBox = new JCheckBox();
                checkBox.setSelected(Boolean.parseBoolean(param.getDefaultValue()));
                return checkBox;

            case ENUM:
                JComboBox<String> comboBox = new JComboBox<>(param.getOptions());
                comboBox.setSelectedItem(param.getDefaultValue());
                return comboBox;

            case NUMBER:
                try {
                    // Parse the default value safely
                    double defaultValue = 0;
                    String defaultStr = param.getDefaultValue();
                    if (defaultStr != null && !defaultStr.isEmpty()) {
                        defaultValue = Double.parseDouble(defaultStr);
                    }

                    // Create spinner with proper range
                    SpinnerNumberModel model = new SpinnerNumberModel(
                            defaultValue,           // initial value
                            0.0,                    // minimum
                            1000000.0,              // maximum
                            1.0                     // step
                    );
                    JSpinner spinner = new JSpinner(model);
                    spinner.setEditor(new JSpinner.NumberEditor(spinner));
                    return spinner;

                } catch (NumberFormatException e) {
                    // Fallback to default if parsing fails
                    SpinnerNumberModel model = new SpinnerNumberModel(
                            0.0,                    // initial value
                            0.0,                    // minimum
                            1000000.0,              // maximum
                            1.0                     // step
                    );
                    JSpinner spinner = new JSpinner(model);
                    spinner.setEditor(new JSpinner.NumberEditor(spinner));
                    return spinner;
                }

            case TEXT:
                JTextArea textArea = new JTextArea(3, 20);
                textArea.setText(param.getDefaultValue());
                textArea.setLineWrap(true);
                textArea.setWrapStyleWord(true);
                JScrollPane scrollPane = new JScrollPane(textArea);
                scrollPane.setPreferredSize(new Dimension(200, 60));
                return scrollPane;

            case CODE_SELECTION:
                JTextArea codeArea = new JTextArea(5, 20);
                if (currentContext != null && currentContext.getSelectedText() != null) {
                    codeArea.setText(currentContext.getSelectedText());
                } else {
                    codeArea.setText(param.getDefaultValue());
                }
                codeArea.setLineWrap(true);
                codeArea.setWrapStyleWord(true);
                codeArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
                JScrollPane codeScroll = new JScrollPane(codeArea);
                codeScroll.setPreferredSize(new Dimension(200, 100));
                return codeScroll;

            case FILE_PATH:
                JPanel filePanel = new JPanel(new BorderLayout(5, 0));
                JTextField pathField = new JTextField(param.getDefaultValue());
                JButton browseButton = new JButton("...");
                browseButton.setPreferredSize(new Dimension(30, 25));
                browseButton.addActionListener(e -> {
                    JFileChooser chooser = new JFileChooser();
                    chooser.setFileSelectionMode(JFileChooser.FILES_AND_DIRECTORIES);
                    if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                        pathField.setText(chooser.getSelectedFile().getAbsolutePath());
                    }
                });
                filePanel.add(pathField, BorderLayout.CENTER);
                filePanel.add(browseButton, BorderLayout.EAST);
                return filePanel;

            case STRING:
            default:
                JTextField textField = new JTextField(param.getDefaultValue());
                textField.setPreferredSize(new Dimension(200, 25));
                return textField;
        }
    }

    private void executeSelectedSkill() {
        SkillManager.SkillMetadata meta = skillList.getSelectedValue();
        if (meta == null) return;
        
        Skill skill = skillManager.loadSkill(meta.getId());
        if (skill == null) return;
        
        // Update context with latest IDE state
        refreshContext();
        
        // Build context with parameters
        SkillContext.Builder contextBuilder = new SkillContext.Builder(project)
            .withUserInput(searchField.getText())
            .withEditor(currentContext.getEditor())
            .withPsiFile(currentContext.getPsiFile())
            .withSelectedElement(currentContext.getSelectedElement())
            .withSelectedText(currentContext.getSelectedText())
            .withProjectConfig(currentContext.getProjectConfig())
            .withConversationManager(currentContext.getConversationManager());
        
        // Add parameter values from UI
        for (Map.Entry<String, JComponent> entry : parameterInputs.entrySet()) {
            String paramName = entry.getKey();
            JComponent input = entry.getValue();
            Object value = extractParameterValue(input);
            contextBuilder.withParameter(paramName, value);
        }
        
        SkillContext skillContext = contextBuilder.build();
        
        // Disable button during execution
        executeButton.setEnabled(false);
        executeButton.setText("Executing...");
        
        // Add to recent list
        addToRecent(meta);
        
        // Execute skill
        skill.execute(skillContext, new StreamController())
            .thenAccept(result -> {
                SwingUtilities.invokeLater(() -> {
                    executeButton.setEnabled(true);
                    executeButton.setText("Execute Skill");
                    showSkillResult(result);
                });
            })
            .exceptionally(error -> {
                SwingUtilities.invokeLater(() -> {
                    executeButton.setEnabled(true);
                    executeButton.setText("Execute Skill");
                    JOptionPane.showMessageDialog(this,
                        "Error executing skill: " + error.getMessage(),
                        "Error", JOptionPane.ERROR_MESSAGE);
                });
                return null;
            });
    }
    
    private Object extractParameterValue(JComponent input) {
        if (input instanceof JCheckBox) {
            return ((JCheckBox) input).isSelected();
        } else if (input instanceof JComboBox) {
            return ((JComboBox<?>) input).getSelectedItem();
        } else if (input instanceof JSpinner) {
            return ((JSpinner) input).getValue();
        } else if (input instanceof JScrollPane) {
            JViewport viewport = ((JScrollPane) input).getViewport();
            if (viewport.getView() instanceof JTextArea) {
                return ((JTextArea) viewport.getView()).getText();
            }
        } else if (input instanceof JTextField) {
            return ((JTextField) input).getText();
        } else if (input instanceof JPanel) {
            // Handle file path panel
            Component[] components = ((JPanel) input).getComponents();
            for (Component comp : components) {
                if (comp instanceof JTextField) {
                    return ((JTextField) comp).getText();
                }
            }
        }
        return "";
    }
    
    private void addToRecent(SkillManager.SkillMetadata meta) {
        // Remove if already exists
        for (int i = 0; i < recentListModel.size(); i++) {
            if (recentListModel.getElementAt(i).getId().equals(meta.getId())) {
                recentListModel.remove(i);
                break;
            }
        }
        // Add to beginning
        recentListModel.add(0, meta);
        // Keep only last 10
        while (recentListModel.size() > 10) {
            recentListModel.remove(recentListModel.size() - 1);
        }
    }
    
    private void showSkillResult(SkillResult result) {
        // Create result dialog
        JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(this), "Skill Result", 
                                     Dialog.ModalityType.MODELESS);
        dialog.setSize(600, 400);
        dialog.setLocationRelativeTo(this);
        
        JPanel content = new JPanel(new BorderLayout());
        content.setBorder(new EmptyBorder(10, 10, 10, 10));
        
        JTabbedPane resultTabs = new JTabbedPane();
        
        // Text result tab
        if (result.getText() != null && !result.getText().isEmpty()) {
            JTextArea textArea = new JTextArea();
            textArea.setEditable(false);
            textArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
            textArea.setText(result.getText());
            JBScrollPane textScroll = new JBScrollPane(textArea);
            resultTabs.addTab("Result", textScroll);
        }
        
        // Code suggestions tab
        if (!result.getSuggestions().isEmpty()) {
            JPanel suggestionsPanel = new JPanel(new BorderLayout());
            JTextArea codeArea = new JTextArea();
            codeArea.setEditable(false);
            codeArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
            codeArea.setText(result.getSuggestions().get(0).getCode());
            JBScrollPane codeScroll = new JBScrollPane(codeArea);
            suggestionsPanel.add(codeScroll, BorderLayout.CENTER);
            
            JButton applyButton = new JButton("Apply Suggestion");
            applyButton.addActionListener(e -> {
                applyCodeSuggestion(result.getSuggestions().get(0));
                dialog.dispose();
            });
            
            JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
            buttonPanel.add(applyButton);
            suggestionsPanel.add(buttonPanel, BorderLayout.SOUTH);
            
            resultTabs.addTab("Code Suggestion", suggestionsPanel);
        }
        
        // File changes tab
        if (!result.getFileChanges().isEmpty()) {
            JPanel filesPanel = new JPanel(new BorderLayout());
            DefaultListModel<String> fileListModel = new DefaultListModel<>();
            for (FileChange change : result.getFileChanges()) {
                fileListModel.addElement(change.getPath() + " (" + change.getType() + ")");
            }
            JList<String> fileList = new JBList<>(fileListModel);
            JBScrollPane fileScroll = new JBScrollPane(fileList);
            filesPanel.add(fileScroll, BorderLayout.CENTER);
            
            JButton saveButton = new JButton("Save Files");
            saveButton.addActionListener(e -> {
                saveFileChanges(result.getFileChanges());
                dialog.dispose();
            });
            
            JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
            buttonPanel.add(saveButton);
            filesPanel.add(buttonPanel, BorderLayout.SOUTH);
            
            resultTabs.addTab("Files", filesPanel);
        }
        
        content.add(resultTabs, BorderLayout.CENTER);
        
        JButton closeButton = new JButton("Close");
        closeButton.addActionListener(e -> dialog.dispose());
        
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttonPanel.add(closeButton);
        content.add(buttonPanel, BorderLayout.SOUTH);
        
        dialog.setContentPane(content);
        dialog.setVisible(true);
        
        // Notify listener
        if (executionListener != null) {
            executionListener.onSkillExecuted(result);
        }
    }
    
    private void applyCodeSuggestion(CodeSuggestion suggestion) {
        Editor editor = FileEditorManager.getInstance(project).getSelectedTextEditor();
        if (editor != null) {
            int offset = suggestion.getOffset() >= 0 ? suggestion.getOffset() : 
                        editor.getCaretModel().getOffset();
            
            if (suggestion.isReplaceSelection() && editor.getSelectionModel().hasSelection()) {
                editor.getDocument().replaceString(
                    editor.getSelectionModel().getSelectionStart(),
                    editor.getSelectionModel().getSelectionEnd(),
                    suggestion.getCode()
                );
            } else {
                editor.getDocument().insertString(offset, suggestion.getCode());
            }
        }
    }
    
    private void saveFileChanges(java.util.List<FileChange> changes) {
        StringBuilder message = new StringBuilder("Files to be created/modified:\n\n");
        for (FileChange change : changes) {
            message.append("• ").append(change.getPath()).append(" (").append(change.getType()).append(")\n");
        }
        
        int result = JOptionPane.showConfirmDialog(this,
            message.toString() + "\nProceed with save?",
            "Save Files",
            JOptionPane.YES_NO_OPTION);
            
        if (result == JOptionPane.YES_OPTION) {
            // TODO: Integrate with EnhancedCodeExtractor to save files
            JOptionPane.showMessageDialog(this,
                "Files will be saved. This feature will be integrated with EnhancedCodeExtractor.",
                "Info", JOptionPane.INFORMATION_MESSAGE);
        }
    }
    
    private void showSettings() {
        LLMConfigDialog dialog = new LLMConfigDialog(
            SwingUtilities.getWindowAncestor(this),
            project
        );
        dialog.setVisible(true);
    }
    
    private void showExternalToolsConfig() {
        ExternalActionConfigDialog dialog = new ExternalActionConfigDialog(project);
        dialog.show();
        
        // Refresh tools status after dialog closes
        repaint();
    }
    
    private void refreshContext() {
        currentContext = buildCurrentContext();
        updateContextStatus();
        
        // Update any UI elements that depend on context
        if (skillList.getSelectedValue() != null) {
            Skill skill = skillManager.loadSkill(skillList.getSelectedValue().getId());
            if (skill != null) {
                buildParameterUI(skill);
            }
        }
    }
    
    /**
     * Build context with proper read actions
     */
    private SkillContext buildCurrentContext() {
        Editor editor = FileEditorManager.getInstance(project).getSelectedTextEditor();
        
        // Use AtomicReference to hold values from read action
        AtomicReference<PsiFile> psiFileRef = new AtomicReference<>();
        AtomicReference<String> selectedTextRef = new AtomicReference<>();
        
        if (editor != null) {
            // Get selected text (UI operation - safe on EDT)
            selectedTextRef.set(editor.getSelectionModel().getSelectedText());
            
            // Get PSI file within a read action
            ApplicationManager.getApplication().runReadAction(() -> {
                psiFileRef.set(PsiDocumentManager.getInstance(project).getPsiFile(editor.getDocument()));
            });
        }
        
        return new SkillContext.Builder(project)
            .withEditor(editor)
            .withPsiFile(psiFileRef.get())
            .withSelectedText(selectedTextRef.get())
            .build();
    }
    
    /**
     * Start context updater with proper threading
     */
    private void startContextUpdater() {
        if (contextTimer != null) {
            contextTimer.stop();
        }
        
        contextTimer = new Timer(1000, e -> {
            // Don't update if the timer event is from disposed component
            if (!isShowing()) {
                return;
            }
            
            // Build context with read action
            SkillContext newContext = buildCurrentContext();
            
            if (!contextsEqual(currentContext, newContext)) {
                currentContext = newContext;
                SwingUtilities.invokeLater(() -> {
                    updateContextStatus();
                });
            }
        });
        contextTimer.start();
    }
    
    @Override
    public void removeNotify() {
        super.removeNotify();
        if (contextTimer != null) {
            contextTimer.stop();
            contextTimer = null;
        }
    }
    
    private boolean contextsEqual(SkillContext ctx1, SkillContext ctx2) {
        if (ctx1 == null || ctx2 == null) return false;
        String text1 = ctx1.getSelectedText();
        String text2 = ctx2.getSelectedText();
        if (text1 == null && text2 == null) return true;
        if (text1 == null || text2 == null) return false;
        return text1.equals(text2);
    }
    
    private void reloadSkills() {
        int confirm = JOptionPane.showConfirmDialog(this,
            "Reload skills from .ai-skills folder?\n" +
            "This will load any new or modified skill files.",
            "Reload Skills",
            JOptionPane.YES_NO_OPTION);
            
        if (confirm == JOptionPane.YES_OPTION) {
            skillManager.reloadSkills();
            loadSkills();
            JOptionPane.showMessageDialog(this,
                "Skills reloaded successfully!\n" +
                "Total skills: " + listModel.size(),
                "Reload Complete", JOptionPane.INFORMATION_MESSAGE);
        }
    }
    
    private void onSkillsReloaded() {
        SwingUtilities.invokeLater(() -> {
            loadSkills();
            if (skillList.getSelectedValue() == null && listModel.size() > 0) {
                skillList.setSelectedIndex(0);
            }
        });
    }
    
    public void setSkillExecutionListener(SkillExecutionListener listener) {
        this.executionListener = listener;
    }
    
    /**
     * Custom cell renderer for skills list
     */
    private static class SkillListCellRenderer extends JPanel implements ListCellRenderer<SkillManager.SkillMetadata> {
        private final JLabel nameLabel;
        private final JLabel categoryLabel;
        private final JLabel iconLabel;
        
        public SkillListCellRenderer() {
            setLayout(new BorderLayout(5, 3));
            setBorder(new EmptyBorder(8, 10, 8, 10));
            
            iconLabel = new JLabel();
            iconLabel.setFont(iconLabel.getFont().deriveFont(14f));
            
            nameLabel = new JLabel();
            nameLabel.setFont(nameLabel.getFont().deriveFont(Font.BOLD));
            
            categoryLabel = new JLabel();
            categoryLabel.setFont(categoryLabel.getFont().deriveFont(11f));
            categoryLabel.setForeground(Color.GRAY);
            
            JPanel textPanel = new JPanel(new BorderLayout());
            textPanel.setOpaque(false);
            textPanel.add(nameLabel, BorderLayout.NORTH);
            textPanel.add(categoryLabel, BorderLayout.SOUTH);
            
            add(iconLabel, BorderLayout.WEST);
            add(textPanel, BorderLayout.CENTER);
        }
        
        @Override
        public Component getListCellRendererComponent(JList<? extends SkillManager.SkillMetadata> list,
                                                      SkillManager.SkillMetadata value,
                                                      int index,
                                                      boolean isSelected,
                                                      boolean cellHasFocus) {
            nameLabel.setText(value.getName());
            categoryLabel.setText(value.getCategory().getDisplayName());
            iconLabel.setText(value.getCategory().getIcon());
            
            if (isSelected) {
                setBackground(list.getSelectionBackground());
                nameLabel.setForeground(list.getSelectionForeground());
                categoryLabel.setForeground(list.getSelectionForeground().darker());
            } else {
                setBackground(list.getBackground());
                nameLabel.setForeground(list.getForeground());
                categoryLabel.setForeground(Color.GRAY);
            }
            
            setOpaque(true);
            return this;
        }
    }
}