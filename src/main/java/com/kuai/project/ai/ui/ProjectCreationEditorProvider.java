package com.kuai.project.ai.ui;

import com.intellij.openapi.fileEditor.*;
import com.intellij.openapi.project.DumbAware;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.util.Key;
import com.intellij.openapi.vfs.VirtualFile;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.*;
import java.beans.PropertyChangeListener;

/**
 * Provider for the AI Project Creator editor
 */
public class ProjectCreationEditorProvider implements FileEditorProvider, DumbAware {
    private static final String EDITOR_TYPE_ID = "ai-project-creator";

    @Override
    public boolean accept(@NotNull Project project, @NotNull VirtualFile file) {
        return file.getName().equals("AI Project Creator");
    }

    @NotNull
    @Override
    public FileEditor createEditor(@NotNull Project project, @NotNull VirtualFile file) {
        return new ProjectCreationEditor(project, file);
    }

    @NotNull
    @Override
    public String getEditorTypeId() {
        return EDITOR_TYPE_ID;
    }

    @NotNull
    @Override
    public FileEditorPolicy getPolicy() {
        return FileEditorPolicy.HIDE_DEFAULT_EDITOR;
    }

    /**
     * Custom file editor that wraps the ProjectCreationPanel
     */
    private static class ProjectCreationEditor implements FileEditor {
        private final ProjectCreationPanel panel;
        private final VirtualFile file;

        public ProjectCreationEditor(@NotNull Project project, @NotNull VirtualFile file) {
            this.file = file;
            this.panel = new ProjectCreationPanel(project);
        }

        @NotNull
        @Override
        public JComponent getComponent() {
            return panel;
        }

        @Nullable
        @Override
        public JComponent getPreferredFocusedComponent() {
            return panel;
        }

        @NotNull
        @Override
        public String getName() {
            return "AI Project Creator";
        }

        @Override
        public void setState(@NotNull FileEditorState state) {
            // No state to restore
        }

        @Override
        public boolean isModified() {
            return false;
        }

        @Override
        public boolean isValid() {
            return true;
        }

        @Override
        public void addPropertyChangeListener(@NotNull PropertyChangeListener listener) {
            // No properties to listen to
        }

        @Override
        public void removePropertyChangeListener(@NotNull PropertyChangeListener listener) {
            // No properties to listen to
        }

        @Override
        public void dispose() {
            Disposer.dispose(panel);
        }

        @Nullable
        @Override
        public VirtualFile getFile() {
            return file;
        }

        @Nullable
        @Override
        public <T> T getUserData(@NotNull Key<T> key) {
            return null;
        }

        @Override
        public <T> void putUserData(@NotNull Key<T> key, @Nullable T value) {
            // No user data to store
        }
    }
}