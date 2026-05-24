package com.kuai.project.ai.debug;

import com.intellij.openapi.options.Configurable;
import com.intellij.openapi.options.ConfigurationException;
import com.intellij.openapi.project.Project;
import com.intellij.ui.components.JBCheckBox;
import com.intellij.ui.components.JBTextField;
import org.jetbrains.annotations.Nls;
import org.jetbrains.annotations.Nullable;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.TitledBorder;
import java.awt.*;

/**
 * Settings panel for Debug Automation feature
 */
public class DebugSettingsPanel implements Configurable {
    
    private final Project project;
    private JPanel mainPanel;
    
    // Settings components
    private JBCheckBox enabledCheckbox;
    private JBCheckBox detectCompilationErrorsCheckbox;
    private JBCheckBox detectRuntimeExceptionsCheckbox;
    private JBCheckBox detectTestFailuresCheckbox;
    private ButtonGroup notificationGroup;
    private JRadioButton notifyImmediately;
    private JRadioButton notifyAfterDelay;
    private JRadioButton noNotifications;
    private JBCheckBox autoApplyFixesCheckbox;
    private JBTextField maxAttemptsField;
    private JBCheckBox recompileAfterFixCheckbox;
    private JBCheckBox rerunTestsAfterFixCheckbox;
    private JBCheckBox showVerificationResultsCheckbox;
    private JBCheckBox saveSessionsCheckbox;
    private JBTextField sessionHistoryLimitField;
    
    public DebugSettingsPanel(Project project) {
        this.project = project;
    }
    
    @Nls(capitalization = Nls.Capitalization.Title)
    @Override
    public String getDisplayName() {
        return "Debug Automation";
    }
    
    @Nullable
    @Override
    public JComponent createComponent() {
        mainPanel = new JPanel(new BorderLayout());
        mainPanel.setBorder(new EmptyBorder(10, 10, 10, 10));
        
        JPanel settingsPanel = new JPanel();
        settingsPanel.setLayout(new BoxLayout(settingsPanel, BoxLayout.Y_AXIS));
        
        // General Settings
        JPanel generalPanel = new JPanel(new GridLayout(0, 1, 5, 5));
        generalPanel.setBorder(new TitledBorder("General"));
        
        enabledCheckbox = new JBCheckBox("Enable automatic error detection");
        enabledCheckbox.setSelected(true);
        generalPanel.add(enabledCheckbox);
        
        settingsPanel.add(generalPanel);
        settingsPanel.add(Box.createVerticalStrut(10));
        
        // Error Detection Settings
        JPanel detectionPanel = new JPanel(new GridLayout(0, 1, 5, 5));
        detectionPanel.setBorder(new TitledBorder("Error Types to Detect"));
        
        detectCompilationErrorsCheckbox = new JBCheckBox("Compilation errors");
        detectCompilationErrorsCheckbox.setSelected(true);
        
        detectRuntimeExceptionsCheckbox = new JBCheckBox("Runtime exceptions");
        detectRuntimeExceptionsCheckbox.setSelected(true);
        
        detectTestFailuresCheckbox = new JBCheckBox("Test failures");
        detectTestFailuresCheckbox.setSelected(true);
        
        detectionPanel.add(detectCompilationErrorsCheckbox);
        detectionPanel.add(detectRuntimeExceptionsCheckbox);
        detectionPanel.add(detectTestFailuresCheckbox);
        
        settingsPanel.add(detectionPanel);
        settingsPanel.add(Box.createVerticalStrut(10));
        
        // Notification Settings
        JPanel notificationPanel = new JPanel(new GridLayout(0, 1, 5, 5));
        notificationPanel.setBorder(new TitledBorder("Notification Behavior"));
        
        notificationGroup = new ButtonGroup();
        
        notifyImmediately = new JRadioButton("Show notification immediately");
        notifyImmediately.setSelected(true);
        notificationGroup.add(notifyImmediately);
        
        notifyAfterDelay = new JRadioButton("Show notification after 3 seconds");
        notificationGroup.add(notifyAfterDelay);
        
        noNotifications = new JRadioButton("Don't show notifications (manual debug only)");
        notificationGroup.add(noNotifications);
        
        notificationPanel.add(notifyImmediately);
        notificationPanel.add(notifyAfterDelay);
        notificationPanel.add(noNotifications);
        
        settingsPanel.add(notificationPanel);
        settingsPanel.add(Box.createVerticalStrut(10));
        
        // Fix Application Settings
        JPanel fixPanel = new JPanel(new GridLayout(0, 1, 5, 5));
        fixPanel.setBorder(new TitledBorder("Fix Application"));
        
        autoApplyFixesCheckbox = new JBCheckBox("Auto-apply fixes (requires confirmation)");
        autoApplyFixesCheckbox.setSelected(false);
        
        JPanel maxAttemptsPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        maxAttemptsPanel.add(new JLabel("Maximum fix attempts:"));
        maxAttemptsField = new JBTextField("3", 5);
        maxAttemptsPanel.add(maxAttemptsField);
        
        fixPanel.add(autoApplyFixesCheckbox);
        fixPanel.add(maxAttemptsPanel);
        
        settingsPanel.add(fixPanel);
        settingsPanel.add(Box.createVerticalStrut(10));
        
        // Verification Settings
        JPanel verificationPanel = new JPanel(new GridLayout(0, 1, 5, 5));
        verificationPanel.setBorder(new TitledBorder("Verification"));
        
        recompileAfterFixCheckbox = new JBCheckBox("Recompile after applying fix");
        recompileAfterFixCheckbox.setSelected(true);
        
        rerunTestsAfterFixCheckbox = new JBCheckBox("Re-run tests after applying fix");
        rerunTestsAfterFixCheckbox.setSelected(true);
        
        showVerificationResultsCheckbox = new JBCheckBox("Show verification results");
        showVerificationResultsCheckbox.setSelected(true);
        
        verificationPanel.add(recompileAfterFixCheckbox);
        verificationPanel.add(rerunTestsAfterFixCheckbox);
        verificationPanel.add(showVerificationResultsCheckbox);
        
        settingsPanel.add(verificationPanel);
        settingsPanel.add(Box.createVerticalStrut(10));
        
        // Session Tracking Settings
        JPanel sessionPanel = new JPanel(new GridLayout(0, 1, 5, 5));
        sessionPanel.setBorder(new TitledBorder("Session Tracking"));
        
        saveSessionsCheckbox = new JBCheckBox("Save debug sessions");
        saveSessionsCheckbox.setSelected(true);
        
        JPanel historyLimitPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        historyLimitPanel.add(new JLabel("Session history limit:"));
        sessionHistoryLimitField = new JBTextField("50", 5);
        historyLimitPanel.add(sessionHistoryLimitField);
        
        sessionPanel.add(saveSessionsCheckbox);
        sessionPanel.add(historyLimitPanel);
        
        settingsPanel.add(sessionPanel);
        
        // Add scroll pane
        JScrollPane scrollPane = new JScrollPane(settingsPanel);
        scrollPane.setBorder(null);
        mainPanel.add(scrollPane, BorderLayout.CENTER);
        
        // Load current settings
        loadSettings();
        
        return mainPanel;
    }
    
    private void loadSettings() {
        DebugAssistantService service = project.getService(DebugAssistantService.class);
        if (service != null) {
            enabledCheckbox.setSelected(service.isEnabled());
            maxAttemptsField.setText(String.valueOf(3)); // Default
            sessionHistoryLimitField.setText(String.valueOf(service.getMaxSessionHistory()));
        }
    }
    
    @Override
    public boolean isModified() {
        DebugAssistantService service = project.getService(DebugAssistantService.class);
        if (service == null) return false;
        
        if (enabledCheckbox.isSelected() != service.isEnabled()) return true;
        
        try {
            int historyLimit = Integer.parseInt(sessionHistoryLimitField.getText());
            if (historyLimit != service.getMaxSessionHistory()) return true;
        } catch (NumberFormatException e) {
            // Ignore
        }
        
        return false;
    }
    
    @Override
    public void apply() throws ConfigurationException {
        DebugAssistantService service = project.getService(DebugAssistantService.class);
        if (service == null) return;
        
        // Validate inputs
        try {
            int maxAttempts = Integer.parseInt(maxAttemptsField.getText());
            if (maxAttempts < 1 || maxAttempts > 10) {
                throw new ConfigurationException("Max attempts must be between 1 and 10");
            }
        } catch (NumberFormatException e) {
            throw new ConfigurationException("Max attempts must be a number");
        }
        
        try {
            int historyLimit = Integer.parseInt(sessionHistoryLimitField.getText());
            if (historyLimit < 1 || historyLimit > 1000) {
                throw new ConfigurationException("Session history limit must be between 1 and 1000");
            }
            service.setMaxSessionHistory(historyLimit);
        } catch (NumberFormatException e) {
            throw new ConfigurationException("Session history limit must be a number");
        }
        
        // Apply settings
        service.setEnabled(enabledCheckbox.isSelected());
    }
    
    @Override
    public void reset() {
        loadSettings();
    }
}