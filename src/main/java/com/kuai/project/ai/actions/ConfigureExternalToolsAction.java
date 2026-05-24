package com.kuai.project.ai.actions;

import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.project.Project;
import com.kuai.project.ai.ui.skills.ExternalActionConfigDialog;
import org.jetbrains.annotations.NotNull;

public class ConfigureExternalToolsAction extends AnAction {
    
    @Override
    public void actionPerformed(@NotNull AnActionEvent e) {
        Project project = e.getProject();
        if (project == null) return;
        
        ExternalActionConfigDialog dialog = new ExternalActionConfigDialog(project);
        dialog.show();
    }
}