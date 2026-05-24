package com.kuai.project.ai.deepseek;

import com.intellij.icons.AllIcons;
import com.intellij.openapi.actionSystem.*;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.Messages;
import com.intellij.openapi.ui.Splitter;
import com.intellij.ui.JBColor;
import com.intellij.ui.components.*;
import com.intellij.ui.table.JBTable;
import com.intellij.util.ui.JBUI;
import com.intellij.util.ui.UIUtil;
import com.kuai.project.ai.services.ConversationManager;
import com.kuai.project.ai.services.llm.LLMService;
import org.jetbrains.annotations.NotNull;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.ArrayList;

/**
 * Main UI panel for DeepSeek Session Management
 * Displays modules, summaries, and decisions
 */
public class DeepSeekSessionPanel extends JPanel {
    
    private final Project project;
    private final DeepSeekSessionManager sessionManager;
    private final DeepSeekSummarizer summarizer;
    
    // UI Components
    private JBTable modulesTable;
    private DefaultTableModel modulesTableModel;
    private JTextArea summaryArea;
    private JBList<DeepSeekDecision> decisionsList;
    private DefaultListModel<DeepSeekDecision> decisionsListModel;
    private JLabel statusLabel;
    private JLabel tokenLabel;
    private JButton newModuleButton;
    private JButton switchButton;
    private JButton summarizeButton;
    private JButton recordDecisionButton;
    private JButton deleteButton;
    private JButton exportButton;
    
    // Current selection
    private DeepSeekModule selectedModule;
    
    public DeepSeekSessionPanel(Project project) {
        this.project = project;
        this.sessionManager = new DeepSeekSessionManager(project);
        this.summarizer = new DeepSeekSummarizer(project);
        
        setLayout(new BorderLayout());
        setBorder(JBUI.Borders.empty(5));
        
        initComponents();
        refreshModules();
        
        // Auto-select current module if any
        DeepSeekModule current = sessionManager.getCurrentModule();
        if (current != null) {
            selectModule(current);
        }
    }
    
    private void initComponents() {
        // Create toolbar
        JPanel toolbarPanel = createToolbar();
        add(toolbarPanel, BorderLayout.NORTH);
        
        // Create main split pane
        Splitter mainSplitter = new Splitter(false, 0.3f);
        
        // Left panel: Modules list
        JPanel leftPanel = createModulesPanel();
        mainSplitter.setFirstComponent(leftPanel);
        
        // Right panel: Details (summary + decisions)
        JPanel rightPanel = createDetailsPanel();
        mainSplitter.setSecondComponent(rightPanel);
        
        add(mainSplitter, BorderLayout.CENTER);
        
        // Status bar
        JPanel statusBar = createStatusBar();
        add(statusBar, BorderLayout.SOUTH);
    }
    
//    private JPanel createToolbar() {
//        JPanel toolbar = new JPanel(new BorderLayout());
//        toolbar.setBorder(JBUI.Borders.empty(0, 0, 5, 0));
//
//        // Left side buttons
//        JPanel leftButtons = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
//        leftButtons.setOpaque(false);
//
//        newModuleButton = new JButton("New Module", AllIcons.General.Add);
//        newModuleButton.setToolTipText("Create a new development module");
//        newModuleButton.addActionListener(e -> createNewModule());
//
//        // FIXED: Correct icon name
//        switchButton = new JButton("Switch", AllIcons.Actions.MoveToAnotherChangelist);
//        switchButton.setToolTipText("Switch to selected module");
//        switchButton.setEnabled(false);
//        switchButton.addActionListener(e -> switchToModule());
//
//        summarizeButton = new JButton("Summarize", AllIcons.Actions.IntentionBulb);
//        summarizeButton.setToolTipText("Generate summary for selected module");
//        summarizeButton.setEnabled(false);
//        summarizeButton.addActionListener(e -> summarizeModule());
//
//        recordDecisionButton = new JButton("Record Decision", AllIcons.Actions.EditSource);
//        recordDecisionButton.setToolTipText("Record a technical decision");
//        recordDecisionButton.setEnabled(false);
//        recordDecisionButton.addActionListener(e -> recordDecision());
//
//        deleteButton = new JButton("Delete", AllIcons.Actions.GC);
//        deleteButton.setToolTipText("Delete selected module");
//        deleteButton.setEnabled(false);
//        deleteButton.addActionListener(e -> deleteModule());
//
//        exportButton = new JButton("Export", AllIcons.ToolbarDecorator.Export);
//        exportButton.setToolTipText("Export project summary");
//        exportButton.setEnabled(true);
//        exportButton.addActionListener(e -> exportSummary());
//
//        leftButtons.add(newModuleButton);
//        leftButtons.add(switchButton);
//        leftButtons.add(summarizeButton);
//        leftButtons.add(recordDecisionButton);
//        leftButtons.add(deleteButton);
//        leftButtons.add(exportButton);
//
//        toolbar.add(leftButtons, BorderLayout.WEST);
//
//        return toolbar;
//    }
    private JPanel createToolbar() {
        JPanel toolbar = new JPanel(new BorderLayout());
        toolbar.setBorder(JBUI.Borders.empty(0, 0, 5, 0));

        // Left side buttons
        JPanel leftButtons = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        leftButtons.setOpaque(false);

        newModuleButton = new JButton("New Module", AllIcons.General.Add);
        newModuleButton.setToolTipText("Create a new development module");
        newModuleButton.addActionListener(e -> createNewModule());

        // FIXED: Use correct icon name - MoveToAnotherChangelist doesn't exist
        // Using ArrowRight as an alternative for "Switch"
        switchButton = new JButton("Switch", AllIcons.Actions.Forward);
        switchButton.setToolTipText("Switch to selected module");
        switchButton.setEnabled(false);
        switchButton.addActionListener(e -> switchToModule());

        summarizeButton = new JButton("Summarize", AllIcons.Actions.IntentionBulb);
        summarizeButton.setToolTipText("Generate summary for selected module");
        summarizeButton.setEnabled(false);
        summarizeButton.addActionListener(e -> summarizeModule());

        recordDecisionButton = new JButton("Record Decision", AllIcons.Actions.EditSource);
        recordDecisionButton.setToolTipText("Record a technical decision");
        recordDecisionButton.setEnabled(false);
        recordDecisionButton.addActionListener(e -> recordDecision());

        deleteButton = new JButton("Delete", AllIcons.Actions.GC);
        deleteButton.setToolTipText("Delete selected module");
        deleteButton.setEnabled(false);
        deleteButton.addActionListener(e -> deleteModule());

        exportButton = new JButton("Export", AllIcons.ToolbarDecorator.Export);
        exportButton.setToolTipText("Export project summary");
        exportButton.setEnabled(true);
        exportButton.addActionListener(e -> exportSummary());

        leftButtons.add(newModuleButton);
        leftButtons.add(switchButton);
        leftButtons.add(summarizeButton);
        leftButtons.add(recordDecisionButton);
        leftButtons.add(deleteButton);
        leftButtons.add(exportButton);

        toolbar.add(leftButtons, BorderLayout.WEST);

        return toolbar;
    }

    private JPanel createModulesPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(JBUI.Borders.emptyRight(5));
        
        // Header
        JPanel header = new JPanel(new BorderLayout());
        header.setBorder(JBUI.Borders.empty(0, 0, 5, 0));
        
        JLabel titleLabel = new JLabel("📁 Development Modules");
        titleLabel.setFont(titleLabel.getFont().deriveFont(Font.BOLD, 12f));
        header.add(titleLabel, BorderLayout.WEST);
        
        // Search field
        JTextField searchField = new JTextField();
        searchField.putClientProperty("JTextField.placeholderText", "Search modules...");
        searchField.addActionListener(e -> searchModules(searchField.getText()));
        header.add(searchField, BorderLayout.CENTER);
        
        panel.add(header, BorderLayout.NORTH);
        
        // Modules table
        String[] columns = {"Name", "Status", "Messages", "Tokens", "Last Active"};
        modulesTableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        
        modulesTable = new JBTable(modulesTableModel);
        modulesTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        modulesTable.setRowHeight(25);
        modulesTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                int row = modulesTable.getSelectedRow();
                if (row >= 0) {
                    List<DeepSeekModule> modules = sessionManager.getAllModules();
                    if (row < modules.size()) {
                        selectModule(modules.get(row));
                    }
                }
            }
        });
        
        // Custom renderer for status column
        modulesTable.getColumnModel().getColumn(1).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                                                           boolean isSelected, boolean hasFocus,
                                                           int row, int column) {
                Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                if (value != null) {
                    String status = value.toString();
                    if ("ACTIVE".equals(status)) {
                        setForeground(new Color(0, 128, 0));
                    } else if ("COMPLETED".equals(status)) {
                        setForeground(JBColor.blue);
                    } else if ("ARCHIVED".equals(status)) {
                        setForeground(JBColor.gray);
                    } else if ("PAUSED".equals(status)) {
                        setForeground(JBColor.orange);
                    }
                }
                return c;
            }
        });
        
        // Set column widths
        modulesTable.getColumnModel().getColumn(0).setPreferredWidth(150);
        modulesTable.getColumnModel().getColumn(1).setPreferredWidth(80);
        modulesTable.getColumnModel().getColumn(2).setPreferredWidth(70);
        modulesTable.getColumnModel().getColumn(3).setPreferredWidth(70);
        modulesTable.getColumnModel().getColumn(4).setPreferredWidth(120);
        
        JBScrollPane scrollPane = new JBScrollPane(modulesTable);
        scrollPane.setBorder(JBUI.Borders.empty());
        panel.add(scrollPane, BorderLayout.CENTER);
        
        return panel;
    }
    
    private JPanel createDetailsPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(JBUI.Borders.emptyLeft(5));
        
        // Tabbed pane for Summary and Decisions
        JBTabbedPane tabbedPane = new JBTabbedPane();
        
        // Summary tab
        JPanel summaryPanel = new JPanel(new BorderLayout());
        summaryPanel.setBorder(JBUI.Borders.empty(5));
        
        JLabel summaryLabel = new JLabel("Module Summary");
        summaryLabel.setFont(summaryLabel.getFont().deriveFont(Font.BOLD, 11f));
        summaryPanel.add(summaryLabel, BorderLayout.NORTH);
        
        summaryArea = new JTextArea();
        summaryArea.setEditable(false);
        summaryArea.setLineWrap(true);
        summaryArea.setWrapStyleWord(true);
        summaryArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 11));
        summaryArea.setBackground(UIUtil.getPanelBackground());
        summaryArea.setBorder(JBUI.Borders.empty(5));
        
        JBScrollPane summaryScroll = new JBScrollPane(summaryArea);
        summaryScroll.setBorder(JBUI.Borders.empty(5, 0, 0, 0));
        summaryPanel.add(summaryScroll, BorderLayout.CENTER);
        
        tabbedPane.addTab("Summary", AllIcons.Actions.IntentionBulb, summaryPanel);
        
        // Decisions tab
        JPanel decisionsPanel = new JPanel(new BorderLayout());
        decisionsPanel.setBorder(JBUI.Borders.empty(5));
        
        JLabel decisionsLabel = new JLabel("Technical Decisions");
        decisionsLabel.setFont(decisionsLabel.getFont().deriveFont(Font.BOLD, 11f));
        decisionsPanel.add(decisionsLabel, BorderLayout.NORTH);
        
        decisionsListModel = new DefaultListModel<>();
        decisionsList = new JBList<>(decisionsListModel);
        decisionsList.setCellRenderer(new DecisionCellRenderer());
        decisionsList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        decisionsList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                DeepSeekDecision decision = decisionsList.getSelectedValue();
                if (decision != null) {
                    showDecisionDetails(decision);
                }
            }
        });
        
        JBScrollPane decisionsScroll = new JBScrollPane(decisionsList);
        decisionsScroll.setBorder(JBUI.Borders.empty(5, 0, 0, 0));
        decisionsPanel.add(decisionsScroll, BorderLayout.CENTER);
        
        tabbedPane.addTab("Decisions", AllIcons.Actions.EditSource, decisionsPanel);
        
        panel.add(tabbedPane, BorderLayout.CENTER);
        
        return panel;
    }
    
    private JPanel createStatusBar() {
        JPanel statusBar = new JPanel(new BorderLayout());
        statusBar.setBorder(JBUI.Borders.empty(5, 0, 0, 0));
        
        statusLabel = new JLabel("Ready");
        statusLabel.setForeground(JBColor.gray);
        
        tokenLabel = new JLabel("");
        tokenLabel.setForeground(JBColor.gray);
        
        statusBar.add(statusLabel, BorderLayout.WEST);
        statusBar.add(tokenLabel, BorderLayout.EAST);
        
        return statusBar;
    }
    
    /**
     * Refresh modules table
     */
    private void refreshModules() {
        modulesTableModel.setRowCount(0);
        
        List<DeepSeekModule> modules = sessionManager.getAllModules();
        for (DeepSeekModule module : modules) {
            modulesTableModel.addRow(new Object[]{
                module.getName(),
                module.getStatus().toString(),
                module.getMessageCount(),
                formatTokens(module.getEstimatedTokens()),
                module.getFormattedLastActive()
            });
        }
        
        statusLabel.setText("Total modules: " + modules.size());
    }
    
    /**
     * Format token count for display
     */
    private String formatTokens(int tokens) {
        if (tokens < 1000) return tokens + "";
        if (tokens < 1000000) return (tokens / 1000) + "K";
        return (tokens / 1000000) + "M";
    }
    
    /**
     * Select a module
     */
    private void selectModule(DeepSeekModule module) {
        this.selectedModule = module;
        
        // Update button states
        switchButton.setEnabled(true);
        summarizeButton.setEnabled(true);
        recordDecisionButton.setEnabled(true);
        deleteButton.setEnabled(true);
        
        // Update summary area
        if (module.getSummary() != null && !module.getSummary().isEmpty()) {
            summaryArea.setText(module.getSummary());
        } else {
            summaryArea.setText("No summary generated yet. Click 'Summarize' to generate.");
        }
        
        // Update decisions list
        decisionsListModel.clear();
        List<DeepSeekDecision> decisions = sessionManager.getDecisions(module.getId());
        for (DeepSeekDecision decision : decisions) {
            decisionsListModel.addElement(decision);
        }
        
        // Update token label
        int tokens = module.getEstimatedTokens();
        double percent = (tokens * 100.0) / DeepSeekConstants.MAX_TOKENS;
        String color;
        if (tokens >= DeepSeekConstants.AUTO_SUMMARY_THRESHOLD) {
            color = "🔴";
        } else if (tokens >= DeepSeekConstants.WARNING_THRESHOLD) {
            color = "🟡";
        } else {
            color = "🟢";
        }
        tokenLabel.setText(String.format("%s Tokens: %d (%.1f%%)", color, tokens, percent));
        
        statusLabel.setText("Selected: " + module.getName());
    }
    
    /**
     * Create new module
     */
    private void createNewModule() {
        JTextField nameField = new JTextField();
        JTextField descField = new JTextField();
        
        JPanel panel = new JPanel(new GridLayout(0, 1, 5, 5));
        panel.add(new JLabel("Module Name:"));
        panel.add(nameField);
        panel.add(new JLabel("Description:"));
        panel.add(descField);
        
        int result = JOptionPane.showConfirmDialog(
            this,
            panel,
            "Create New Module",
            JOptionPane.OK_CANCEL_OPTION,
            JOptionPane.PLAIN_MESSAGE
        );
        
        if (result == JOptionPane.OK_OPTION) {
            String name = nameField.getText().trim();
            if (name.isEmpty()) {
                Messages.showErrorDialog("Module name cannot be empty", "Error");
                return;
            }
            
            DeepSeekModule module = sessionManager.createModule(name, descField.getText().trim());
            refreshModules();
            selectModule(module);
            
            // Show tip about switching
            DeepSeekNotifications.showNewModuleSuggestion(project, this);
        }
    }
    
    /**
     * Switch to selected module
     */
    private void switchToModule() {
        if (selectedModule == null) return;
        
        DeepSeekModule current = sessionManager.getCurrentModule();
        if (current != null && !current.getId().equals(selectedModule.getId())) {
            boolean confirm = DeepSeekNotifications.confirmModuleSwitch(
                project, current.getName(), selectedModule.getName()
            );
            if (!confirm) return;
        }
        
        sessionManager.switchToModule(selectedModule.getId());
        statusLabel.setText("Switched to: " + selectedModule.getName());
        
        // Highlight in table
        int row = modulesTable.getSelectedRow();
        if (row >= 0) {
            modulesTableModel.setValueAt("ACTIVE", row, 1);
        }
    }
    
    /**
     * Generate summary for selected module
     */
    private void summarizeModule() {
        if (selectedModule == null) return;
        
        summarizeButton.setEnabled(false);
        statusLabel.setText("Generating summary...");
        
        List<ConversationManager.Message> messages = new ConversationManager(project)
            .buildContextMessages(DeepSeekConstants.SUMMARY_MESSAGE_COUNT, DeepSeekConstants.MAX_TOKENS / 2);
        
        summarizer.generateModuleSummary(
            selectedModule.getName(),
            messages,
            summary -> {
                SwingUtilities.invokeLater(() -> {
                    selectedModule.setSummary(summary);
                    sessionManager.saveModule(selectedModule);
                    summaryArea.setText(summary);
                    summarizeButton.setEnabled(true);
                    statusLabel.setText("Summary generated");
                });
            },
            error -> {
                SwingUtilities.invokeLater(() -> {
                    Messages.showErrorDialog("Failed to generate summary: " + error, "Error");
                    summarizeButton.setEnabled(true);
                    statusLabel.setText("Summary failed");
                });
            }
        );
    }
    
    /**
     * Record a technical decision
     */
    private void recordDecision() {
        if (selectedModule == null) return;
        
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
                Messages.showErrorDialog("Title cannot be empty", "Error");
                return;
            }
            
            DeepSeekDecision decision = new DeepSeekDecision(
                selectedModule.getId(),
                title,
                decisionArea.getText().trim()
            );
            decision.setRationale(rationaleArea.getText().trim());
            decision.setMadeBy("User");
            
            sessionManager.recordDecision(decision);
            
            // Refresh decisions list
            decisionsListModel.addElement(decision);
            statusLabel.setText("Decision recorded");
        }
    }
    
    /**
     * Delete selected module
     */
    private void deleteModule() {
        if (selectedModule == null) return;
        
        int result = JOptionPane.showConfirmDialog(
            this,
            "Are you sure you want to delete module: " + selectedModule.getName() + "?\n" +
            "This action cannot be undone.",
            "Delete Module",
            JOptionPane.YES_NO_OPTION,
            JOptionPane.WARNING_MESSAGE
        );
        
        if (result == JOptionPane.YES_OPTION) {
            if (sessionManager.deleteModule(selectedModule.getId())) {
                selectedModule = null;
                refreshModules();
                
                // Clear details
                summaryArea.setText("");
                decisionsListModel.clear();
                switchButton.setEnabled(false);
                summarizeButton.setEnabled(false);
                recordDecisionButton.setEnabled(false);
                deleteButton.setEnabled(false);
                tokenLabel.setText("");
                
                statusLabel.setText("Module deleted");
            }
        }
    }
    
    /**
     * Export project summary
     */
    private void exportSummary() {
        String summary = sessionManager.getProjectSummary();
        
        JTextArea textArea = new JTextArea(summary);
        textArea.setEditable(false);
        textArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 11));
        
        JScrollPane scrollPane = new JScrollPane(textArea);
        scrollPane.setPreferredSize(new Dimension(600, 400));
        
        JOptionPane.showMessageDialog(
            this,
            scrollPane,
            "Project Summary",
            JOptionPane.INFORMATION_MESSAGE
        );
        
        // Also save to file
        sessionManager.saveProjectSummary();
    }
    
    /**
     * Search modules
     */
    private void searchModules(String query) {
        if (query == null || query.trim().isEmpty()) {
            refreshModules();
            return;
        }
        
        modulesTableModel.setRowCount(0);
        
        String lowerQuery = query.toLowerCase();
        List<DeepSeekModule> modules = sessionManager.getAllModules();
        
        for (DeepSeekModule module : modules) {
            if (module.getName().toLowerCase().contains(lowerQuery) ||
                (module.getDescription() != null && module.getDescription().toLowerCase().contains(lowerQuery))) {
                modulesTableModel.addRow(new Object[]{
                    module.getName(),
                    module.getStatus().toString(),
                    module.getMessageCount(),
                    formatTokens(module.getEstimatedTokens()),
                    module.getFormattedLastActive()
                });
            }
        }
        
        statusLabel.setText("Search results: " + modulesTableModel.getRowCount());
    }
    
    /**
     * Show decision details
     */
    private void showDecisionDetails(DeepSeekDecision decision) {
        String details = decision.toSummary();
        
        JTextArea textArea = new JTextArea(details);
        textArea.setEditable(false);
        textArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 11));
        
        JScrollPane scrollPane = new JScrollPane(textArea);
        scrollPane.setPreferredSize(new Dimension(500, 300));
        
        JOptionPane.showMessageDialog(
            this,
            scrollPane,
            "Decision: " + decision.getTitle(),
            JOptionPane.INFORMATION_MESSAGE
        );
    }
    
    /**
     * Custom renderer for decisions list
     * FIXED: Extend DefaultListCellRenderer instead of JBList.DefaultListCellRenderer
     */
    private static class DecisionCellRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value,
                                                      int index, boolean isSelected,
                                                      boolean cellHasFocus) {
            // Call super to get the component
            JLabel label = (JLabel) super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
            
            if (value instanceof DeepSeekDecision) {
                DeepSeekDecision decision = (DeepSeekDecision) value;
                label.setText(decision.getTitle() + " (" + decision.getFormattedTimestamp() + ")");
                
                // Set icon based on status
                switch (decision.getStatus()) {
                    case PROPOSED:
                        label.setIcon(AllIcons.Actions.IntentionBulb);
                        break;
                    case ACCEPTED:
                        label.setIcon(AllIcons.Actions.Checked);
                        label.setForeground(new Color(0, 128, 0));
                        break;
                    case DEPRECATED:
                        label.setIcon(AllIcons.Actions.Cancel);
                        label.setForeground(JBColor.gray);
                        break;
                    case SUPERSEDED:
                        label.setIcon(AllIcons.Actions.EditSource);
                        label.setForeground(JBColor.blue);
                        break;
                }
            }
            
            return label;
        }
    }
}