package com.kuai.project.ai.actions;

import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.fileEditor.FileEditorManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.testFramework.LightVirtualFile;
import com.kuai.project.ai.ui.ProjectCreationEditorProvider;
import org.jetbrains.annotations.NotNull;

/**
 * Action to open the QWen Project Creator in the editor area
 */
public class OpenProjectCreatorAction extends AnAction {

    @Override
    public void actionPerformed(@NotNull AnActionEvent e) {
        Project project = e.getProject();
        if (project == null) {
            return;
        }

        // Create a virtual file that represents our editor
        LightVirtualFile virtualFile = new LightVirtualFile("AI Project Creator");
        virtualFile.setFileType(new ProjectCreatorFileType());
        virtualFile.setWritable(false);

        // Open in editor
        FileEditorManager.getInstance(project).openFile(virtualFile, true);
    }
}