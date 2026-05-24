package com.kuai.project.ai.actions;

import com.intellij.openapi.actionSystem.*;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.project.Project;
import com.kuai.project.ai.services.TemplateManager;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Action that shows all templates in a flat list (alternative entry point)
 */
public class ShowAllTemplatesAction extends ActionGroup {
    
    @NotNull
    @Override
    public AnAction[] getChildren(@Nullable AnActionEvent e) {
        if (e == null) return EMPTY_ARRAY;
        
        Project project = e.getProject();
        Editor editor = e.getData(CommonDataKeys.EDITOR);
        
        if (project == null || editor == null) {
            return EMPTY_ARRAY;
        }
        
        TemplateManager templateManager = new TemplateManager(project);
        List<TemplateManager.PromptTemplate> allTemplates = templateManager.getAllTemplates();
        
        List<AnAction> actions = new ArrayList<>();
        
        // Add each template directly as a menu item
        for (TemplateManager.PromptTemplate template : allTemplates) {
            actions.add(new ShowTemplateAction(template));
        }
        
        return actions.toArray(new AnAction[0]);
    }
}