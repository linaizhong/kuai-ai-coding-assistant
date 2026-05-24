package com.kuai.project.ai.actions;

import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowManager;
import com.intellij.ui.content.Content;
import org.jetbrains.annotations.NotNull;

/**
 * Action to quickly open the Template Browser
 * Accessible via: Tools menu or Ctrl+Alt+T
 */
public class OpenTemplatesAction extends AnAction {
    
    @Override
    public void actionPerformed(@NotNull AnActionEvent e) {
        Project project = e.getProject();
        if (project == null) {
            return;
        }
        
        // Get the tool window
        ToolWindowManager toolWindowManager = ToolWindowManager.getInstance(project);
        ToolWindow toolWindow = toolWindowManager.getToolWindow("AI Assistant");
        
        if (toolWindow != null) {
            // Show the tool window
            toolWindow.show();
            
            // Switch to Templates tab
            for (Content content : toolWindow.getContentManager().getContents()) {
                if (content.getDisplayName() != null && 
                    content.getDisplayName().contains("Templates")) {
                    toolWindow.getContentManager().setSelectedContent(content);
                    break;
                }
            }
        }
    }
    
    @Override
    public void update(@NotNull AnActionEvent e) {
        // Enable only when project is open
        Project project = e.getProject();
        e.getPresentation().setEnabledAndVisible(project != null);
    }
}