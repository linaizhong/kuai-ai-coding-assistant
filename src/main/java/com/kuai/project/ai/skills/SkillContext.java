package com.kuai.project.ai.skills;

import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.project.Project;
import com.intellij.psi.*;
import com.intellij.psi.util.PsiTreeUtil;
import com.kuai.project.ai.models.ProjectConfig;
import com.kuai.project.ai.services.ConversationManager;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * Rich context for skill execution
 */
public class SkillContext {
    private final Project project;
    private final Editor editor;
    private final PsiFile psiFile;
    private final PsiElement selectedElement;
    private final String selectedText;
    private final ProjectConfig projectConfig;
    private final ConversationManager conversationManager;
    private final Map<String, Object> parameters;
    private final String userInput;

    private SkillContext(Builder builder) {
        this.project = builder.project;
        this.editor = builder.editor;
        this.psiFile = builder.psiFile;
        this.selectedElement = builder.selectedElement;
        this.selectedText = builder.selectedText;
        this.projectConfig = builder.projectConfig;
        this.conversationManager = builder.conversationManager;
        this.parameters = builder.parameters != null ? builder.parameters : new HashMap<>();
        this.userInput = builder.userInput;
    }

    public Project getProject() { return project; }
    public Editor getEditor() { return editor; }
    public PsiFile getPsiFile() { return psiFile; }
    public PsiElement getSelectedElement() { return selectedElement; }
    public String getSelectedText() { return selectedText; }
    public ProjectConfig getProjectConfig() { return projectConfig; }
    public ConversationManager getConversationManager() { return conversationManager; }
    public String getUserInput() { return userInput; }

    @SuppressWarnings("unchecked")
    public <T> T getParameter(String key, T defaultValue) {
        if (parameters.containsKey(key)) {
            return (T) parameters.get(key);
        }
        return defaultValue;
    }

    public Map<String, Object> getParameters() {
        return new HashMap<>(parameters);
    }

    /**
     * Detect what's selected (method, class, field, etc.)
     */
    public SelectionType getSelectionType() {
        if (selectedElement == null) return SelectionType.NONE;
        
        if (selectedElement instanceof PsiMethod) return SelectionType.METHOD;
        if (selectedElement instanceof PsiClass) return SelectionType.CLASS;
        if (selectedElement instanceof PsiField) return SelectionType.FIELD;
        if (selectedElement instanceof PsiComment) return SelectionType.COMMENT;
        if (selectedElement instanceof PsiImportStatement) return SelectionType.IMPORT;
        
        return SelectionType.OTHER;
    }

    public enum SelectionType { NONE, METHOD, CLASS, FIELD, COMMENT, IMPORT, OTHER }

    /**
     * Get file extension/language
     */
    public String getFileExtension() {
        return psiFile != null && psiFile.getVirtualFile() != null ? 
            psiFile.getVirtualFile().getExtension() : null;
    }

    /**
     * Get language ID (Java, Kotlin, etc.)
     */
    public String getLanguage() {
        return psiFile != null ? psiFile.getLanguage().getID() : null;
    }

    public static class Builder {
        private final Project project;
        private Editor editor;
        private PsiFile psiFile;
        private PsiElement selectedElement;
        private String selectedText;
        private ProjectConfig projectConfig;
        private ConversationManager conversationManager;
        private Map<String, Object> parameters;
        private String userInput;

        public Builder(Project project) {
            this.project = project;
            this.conversationManager = new ConversationManager(project);
        }

        public Builder withEditor(Editor editor) {
            this.editor = editor;
            return this;
        }

        public Builder withPsiFile(PsiFile psiFile) {
            this.psiFile = psiFile;
            return this;
        }

        public Builder withSelectedElement(PsiElement element) {
            this.selectedElement = element;
            return this;
        }

        public Builder withSelectedText(String text) {
            this.selectedText = text;
            return this;
        }

        public Builder withProjectConfig(ProjectConfig config) {
            this.projectConfig = config;
            return this;
        }

        public Builder withConversationManager(ConversationManager manager) {
            this.conversationManager = manager;
            return this;
        }

        public Builder withParameter(String key, Object value) {
            if (this.parameters == null) {
                this.parameters = new HashMap<>();
            }
            this.parameters.put(key, value);
            return this;
        }

        public Builder withParameters(Map<String, Object> params) {
            this.parameters = params;
            return this;
        }

        public Builder withUserInput(String input) {
            this.userInput = input;
            return this;
        }

        public SkillContext build() {
            return new SkillContext(this);
        }
    }
}