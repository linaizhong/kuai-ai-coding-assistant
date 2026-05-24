package com.kuai.project.ai.debug;

import com.intellij.notification.Notification;
import com.intellij.notification.NotificationType;
import com.intellij.notification.Notifications;
import com.intellij.openapi.compiler.*;
import com.intellij.openapi.project.Project;
import org.jetbrains.annotations.NotNull;

import javax.swing.*;

/**
 * Detects errors from various sources and triggers debug dialog
 * Simplified version - focuses on compilation errors
 */
public class ErrorDetector {
    
    private final Project project;
    private final ErrorContextCollector contextCollector;
    private boolean enabled = true;
    
    public ErrorDetector(Project project) {
        this.project = project;
        this.contextCollector = new ErrorContextCollector(project);
    }
    
    /**
     * Start listening for errors
     */
    public void startListening() {
        // Listen for compilation errors
        CompilerManager compilerManager = CompilerManager.getInstance(project);
        
        // Create listener
        CompilationStatusListener listener = new CompilationStatusListener() {
            @Override
            public void compilationFinished(boolean aborted, int errors, int warnings, 
                                          @NotNull CompileContext context) {
                if (!enabled || aborted || errors == 0) return;
                
                // Get first error
                CompilerMessage[] messages = context.getMessages(CompilerMessageCategory.ERROR);
                if (messages.length > 0) {
                    CompilerMessage firstError = messages[0];
                    handleCompilationError(firstError, context);
                }
            }
        };
        
        // Add listener without project parameter (newer API)
        compilerManager.addCompilationStatusListener(listener);
    }
    
    /**
     * Handle a compilation error
     */
    private void handleCompilationError(CompilerMessage message, CompileContext compileContext) {
        SwingUtilities.invokeLater(() -> {
            // Show notification
            Notification notification = new Notification(
                "AI.Debug.Assistant",
                "Compilation Error Detected",
                "Click to analyze and fix with AI",
                NotificationType.ERROR
            );
            
            notification.addAction(new com.intellij.openapi.actionSystem.AnAction("Analyze with AI") {
                @Override
                public void actionPerformed(@NotNull com.intellij.openapi.actionSystem.AnActionEvent e) {
                    // Collect context
                    ErrorContext errorContext = contextCollector.collectFromCompilationError(
                        message, compileContext);
                    
                    // Show debug dialog
                    DebugDialog dialog = new DebugDialog(project, errorContext);
                    dialog.show();
                    
                    notification.expire();
                }
            });
            
            Notifications.Bus.notify(notification, project);
        });
    }
    
    /**
     * Handle a runtime exception (manually triggered)
     */
    public void handleRuntimeException(String exceptionText) {
        ErrorContext errorContext = contextCollector.collectFromRuntimeException(exceptionText);
        
        SwingUtilities.invokeLater(() -> {
            DebugDialog dialog = new DebugDialog(project, errorContext);
            dialog.show();
        });
    }
    
    /**
     * Handle a test failure (manually triggered)
     */
    public void handleTestFailure(String testName, String failureMessage, String stackTrace) {
        ErrorContext errorContext = contextCollector.collectFromTestFailure(
            testName, failureMessage, stackTrace);
        
        SwingUtilities.invokeLater(() -> {
            DebugDialog dialog = new DebugDialog(project, errorContext);
            dialog.show();
        });
    }
    
    /**
     * Handle manual debug submission
     */
    public void handleManualSubmission(String errorText) {
        ErrorContext errorContext = contextCollector.collectFromManualSubmission(errorText);
        
        SwingUtilities.invokeLater(() -> {
            DebugDialog dialog = new DebugDialog(project, errorContext);
            dialog.show();
        });
    }
    
    /**
     * Enable/disable error detection
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }
    
    public boolean isEnabled() {
        return enabled;
    }
}