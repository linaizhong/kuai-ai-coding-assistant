package com.kuai.project.ai.actions;

import com.intellij.openapi.fileTypes.FileType;
import com.intellij.openapi.vfs.VirtualFile;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.*;

/**
 * Custom file type for AI Project Creator
 */
public class ProjectCreatorFileType implements FileType {
    public static final ProjectCreatorFileType INSTANCE = new ProjectCreatorFileType();

    @NotNull
    @Override
    public String getName() {
        return "AI Project Creator";
    }

    @NotNull
    @Override
    public String getDescription() {
        return "AI Project Creator";
    }

    @NotNull
    @Override
    public String getDefaultExtension() {
        return "";
    }

    @Nullable
    @Override
    public Icon getIcon() {
        return null;
    }

    @Override
    public boolean isBinary() {
        return true;
    }
}