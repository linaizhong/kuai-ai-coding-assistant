package com.kuai.project.ai.actions;

import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowManager;
import com.intellij.ui.content.Content;
import org.jetbrains.annotations.NotNull;

public class OpenSkillsAction extends AnAction {
    
    @Override
    public void actionPerformed(@NotNull AnActionEvent e) {
        Project project = e.getProject();
        if (project == null) return;
        
        ToolWindow toolWindow = ToolWindowManager.getInstance(project).getToolWindow("AI Assistant");
        if (toolWindow != null) {
            toolWindow.show();
            for (Content content : toolWindow.getContentManager().getContents()) {
                if (content.getDisplayName() != null && content.getDisplayName().contains("Skills")) {
                    toolWindow.getContentManager().setSelectedContent(content);
                    break;
                }
            }
        }
    }
}