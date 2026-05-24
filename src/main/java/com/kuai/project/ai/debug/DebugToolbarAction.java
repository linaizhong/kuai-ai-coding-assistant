package com.kuai.project.ai.debug;

import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.DialogWrapper;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * Toolbar action to manually submit errors for debugging
 */
public class DebugToolbarAction extends AnAction {
    
    public DebugToolbarAction() {
        super("Debug This", "Analyze and fix errors with AI", null);
    }
    
    @Override
    public void actionPerformed(@NotNull AnActionEvent e) {
        Project project = e.getProject();
        if (project == null) return;
        
        // Show input dialog
        ManualDebugDialog inputDialog = new ManualDebugDialog(project);
        if (inputDialog.showAndGet()) {
            String errorText = inputDialog.getErrorText();
            if (errorText != null && !errorText.trim().isEmpty()) {
                // Create error detector and handle submission
                ErrorDetector detector = new ErrorDetector(project);
                detector.handleManualSubmission(errorText);
            }
        }
    }
    
    /**
     * Dialog for manual error submission
     */
    private static class ManualDebugDialog extends DialogWrapper {
        
        private JTextArea errorTextArea;
        
        protected ManualDebugDialog(Project project) {
            super(project);
            setTitle("Manual Debug Submission");
            init();
        }
        
        @Nullable
        @Override
        protected JComponent createCenterPanel() {
            JPanel panel = new JPanel(new BorderLayout(10, 10));
            panel.setBorder(new EmptyBorder(10, 10, 10, 10));
            panel.setPreferredSize(new Dimension(600, 400));
            
            JLabel instructionLabel = new JLabel(
                "<html><b>Paste your error message or describe the issue:</b><br>" +
                "This can be a compilation error, exception stack trace, or description of a problem.</html>"
            );
            instructionLabel.setBorder(new EmptyBorder(0, 0, 10, 0));
            
            errorTextArea = new JTextArea();
            errorTextArea.setLineWrap(true);
            errorTextArea.setWrapStyleWord(true);
            errorTextArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
            
            JScrollPane scrollPane = new JScrollPane(errorTextArea);
            
            panel.add(instructionLabel, BorderLayout.NORTH);
            panel.add(scrollPane, BorderLayout.CENTER);
            
            return panel;
        }
        
        public String getErrorText() {
            return errorTextArea.getText();
        }
    }
}