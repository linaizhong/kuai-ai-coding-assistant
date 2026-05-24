package com.kuai.project.ai.ui.skills;

import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.DialogWrapper;
import com.intellij.ui.components.JBScrollPane;
import com.intellij.ui.components.JBTextField;
import com.intellij.util.ui.FormBuilder;
import com.kuai.project.ai.skills.external.CommandExecutor;
import com.kuai.project.ai.skills.external.ExternalActionManager;
import org.jetbrains.annotations.Nullable;

import javax.swing.*;
import java.awt.*;
import java.util.HashMap;
import java.util.Map;

public class ExternalActionConfigDialog extends DialogWrapper {
    
    private final Project project;
    private final ExternalActionManager actionManager;
    private final Map<String, JBTextField> pathFields = new HashMap<>();
    
    public ExternalActionConfigDialog(Project project) {
        super(project);
        this.project = project;
        this.actionManager = new ExternalActionManager(project);
        setTitle("External Tools Configuration");
        setSize(500, 400);
        init();
    }
    
    @Override
    protected @Nullable JComponent createCenterPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        FormBuilder formBuilder = FormBuilder.createFormBuilder();
        
        for (Map.Entry<String, ExternalActionManager.ToolConfig> entry : 
             actionManager.getAllTools().entrySet()) {
            String toolName = entry.getKey();
            ExternalActionManager.ToolConfig config = entry.getValue();
            
            JPanel toolPanel = new JPanel(new BorderLayout(5, 0));
            JLabel nameLabel = new JLabel(toolName + ":");
            nameLabel.setPreferredSize(new Dimension(80, 25));
            
            JBTextField pathField = new JBTextField();
            String currentPath = actionManager.getToolPath(toolName);
            pathField.setText(currentPath != null ? currentPath : "");
            pathFields.put(toolName, pathField);
            
            JButton testButton = new JButton("Test");
            testButton.addActionListener(e -> testTool(toolName, pathField.getText()));
            
            toolPanel.add(nameLabel, BorderLayout.WEST);
            toolPanel.add(pathField, BorderLayout.CENTER);
            toolPanel.add(testButton, BorderLayout.EAST);
            
            formBuilder.addComponent(toolPanel);
        }
        
        JBScrollPane scrollPane = new JBScrollPane(formBuilder.getPanel());
        scrollPane.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        panel.add(scrollPane, BorderLayout.CENTER);
        
        return panel;
    }
    
    private void testTool(String toolName, String path) {
        CommandExecutor executor = new CommandExecutor();
        String testPath = path.isEmpty() ? toolName : path;
        boolean available = executor.isCommandAvailable(testPath);
        
        String message = available ? 
            "✅ " + toolName + " is available!" : 
            "❌ " + toolName + " not found at: " + testPath;
        
        JOptionPane.showMessageDialog(this.getContentPanel(), message, 
            "Test Result", available ? JOptionPane.INFORMATION_MESSAGE : JOptionPane.ERROR_MESSAGE);
    }
    
    @Override
    protected void doOKAction() {
        for (Map.Entry<String, JBTextField> entry : pathFields.entrySet()) {
            String path = entry.getValue().getText().trim();
            if (!path.isEmpty()) {
                actionManager.setToolPath(entry.getKey(), path);
            }
        }
        super.doOKAction();
    }
}