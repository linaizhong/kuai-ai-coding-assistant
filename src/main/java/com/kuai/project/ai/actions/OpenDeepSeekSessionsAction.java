package com.kuai.project.ai.actions;

import com.intellij.icons.AllIcons;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowManager;
import com.intellij.ui.content.Content;
import org.jetbrains.annotations.NotNull;

/**
 * Action to open the DeepSeek Sessions tab
 * Can be triggered from Tools menu or keyboard shortcut (Ctrl+Alt+D)
 */
public class OpenDeepSeekSessionsAction extends AnAction {
    
    public OpenDeepSeekSessionsAction() {
        super("Open DeepSeek Sessions", 
              "Open DeepSeek intelligent session manager", 
              AllIcons.Actions.AddList);
    }
    
    @Override
    public void actionPerformed(@NotNull AnActionEvent e) {
        Project project = e.getProject();
        if (project == null) return;
        
        // Get the AI Assistant tool window
        ToolWindow toolWindow = ToolWindowManager.getInstance(project)
            .getToolWindow("AI Assistant");
        
        if (toolWindow != null) {
            // Find the DeepSeek Sessions tab
            for (Content content : toolWindow.getContentManager().getContents()) {
                if (content.getDisplayName().contains("DeepSeek Sessions")) {
                    // Activate the tool window and select the tab
                    toolWindow.activate(() -> {
                        toolWindow.getContentManager().setSelectedContent(content);
                    });
                    return;
                }
            }
            
            // If tab not found, show notification
            com.intellij.notification.NotificationGroupManager.getInstance()
                .getNotificationGroup("AI.DeepSeek.Session")
                .createNotification("DeepSeek Sessions tab not found. Please ensure the plugin is properly loaded.",
                                   com.intellij.notification.NotificationType.WARNING)
                .notify(project);
        }
    }
    
    @Override
    public void update(@NotNull AnActionEvent e) {
        // Enable the action only when a project is open
        Project project = e.getProject();
        e.getPresentation().setEnabledAndVisible(project != null);
    }
}