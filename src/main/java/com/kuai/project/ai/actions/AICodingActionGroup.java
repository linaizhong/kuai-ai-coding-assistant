package com.kuai.project.ai.actions;

import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.CommonDataKeys;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.popup.JBPopupFactory;
import com.intellij.openapi.ui.popup.ListPopup;
import com.intellij.openapi.ui.popup.PopupStep;
import com.intellij.openapi.ui.popup.util.BaseListPopupStep;
import com.intellij.psi.PsiDocumentManager;
import com.intellij.psi.PsiFile;
import com.kuai.project.ai.skills.*;
import com.kuai.project.ai.services.llm.StreamController;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.*;
import java.awt.*;
import java.util.List;

/**
 * Action group that shows all available skills in a popup menu
 */
public class AICodingActionGroup extends AnAction {

    @Override
    public void actionPerformed(@NotNull AnActionEvent e) {
        Project project = e.getProject();
        Editor editor = e.getData(CommonDataKeys.EDITOR);
        
        if (project == null || editor == null) {
            return;
        }
        
        // Get SkillManager
        SkillManager skillManager = project.getService(SkillManager.class);
        
        // Get all skills metadata - don't filter by applicability initially
        List<SkillManager.SkillMetadata> allSkills = skillManager.getAllSkillMetadata();
        
        // Show popup menu with all skills
        showSkillPopup(project, editor, skillManager, allSkills);
    }
    
    private void showSkillPopup(Project project, Editor editor, 
                                 SkillManager skillManager,
                                 List<SkillManager.SkillMetadata> skills) {
        
        if (skills.isEmpty()) {
            JBPopupFactory.getInstance()
                .createMessage("No skills found. Please check if skills are loaded correctly.")
                .showInBestPositionFor(editor);
            return;
        }
        
        // Create a simple list popup
        ListPopup popup = JBPopupFactory.getInstance()
            .createListPopup(new SkillListPopupStep(project, editor, skillManager, skills));
        
        popup.showInBestPositionFor(editor);
    }
    
    @Override
    public void update(@NotNull AnActionEvent e) {
        Project project = e.getProject();
        Editor editor = e.getData(CommonDataKeys.EDITOR);
        
        // Show menu only when in editor
        e.getPresentation().setEnabledAndVisible(project != null && editor != null);
    }
    
    /**
     * Simple list popup step for skills
     */
    private static class SkillListPopupStep extends BaseListPopupStep<SkillManager.SkillMetadata> {
        private final Project project;
        private final Editor editor;
        private final SkillManager skillManager;
        
        public SkillListPopupStep(Project project, 
                                   Editor editor,
                                   SkillManager skillManager,
                                   List<SkillManager.SkillMetadata> skills) {
            super("Kuai AI Coding Help", skills);
            this.project = project;
            this.editor = editor;
            this.skillManager = skillManager;
        }
        
        @Override
        public Icon getIconFor(SkillManager.SkillMetadata value) {
            return null;
        }
        
        @NotNull
        @Override
        public String getTextFor(SkillManager.SkillMetadata value) {
            return value.getName();
        }
        
        @Nullable
        public String getDescriptionFor(SkillManager.SkillMetadata value) {
            return value.getDescription();
        }
        
        @Override
        public PopupStep onChosen(SkillManager.SkillMetadata selected, boolean finalChoice) {
            if (selected == null) return FINAL_CHOICE;
            
            Skill skill = skillManager.loadSkill(selected.getId());
            if (skill == null) return FINAL_CHOICE;
            
            // Execute the skill
            executeSkill(skill);
            
            return FINAL_CHOICE;
        }
        
        private void executeSkill(Skill skill) {
            // Build fresh context
            PsiFile psiFile = PsiDocumentManager.getInstance(project).getPsiFile(editor.getDocument());
            String selectedText = editor.getSelectionModel().getSelectedText();
            
            SkillContext executeContext = new SkillContext.Builder(project)
                .withEditor(editor)
                .withPsiFile(psiFile)
                .withSelectedText(selectedText)
                .build();
            
            // Show progress indicator
            JBPopupFactory.getInstance()
                .createMessage("Executing " + skill.getName() + "...")
                .showInBestPositionFor(editor);
            
            // Execute asynchronously
            skill.execute(executeContext, new StreamController())
                .thenAccept(result -> {
                    SwingUtilities.invokeLater(() -> {
                        showSkillResult(result, skill);
                    });
                })
                .exceptionally(error -> {
                    SwingUtilities.invokeLater(() -> {
                        JBPopupFactory.getInstance()
                            .createMessage("Error: " + error.getMessage())
                            .showInBestPositionFor(editor);
                    });
                    return null;
                });
        }
        
        private void showSkillResult(SkillResult result, Skill skill) {
            // Create result dialog
            JDialog resultDialog = new JDialog();
            resultDialog.setTitle(skill.getName() + " - Result");
            resultDialog.setModal(false);
            resultDialog.setSize(600, 400);
            resultDialog.setLocationRelativeTo(editor.getComponent());
            
            JPanel content = new JPanel(new BorderLayout());
            content.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
            
            JTextArea textArea = new JTextArea();
            textArea.setEditable(false);
            textArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
            textArea.setText(result.getText() != null ? result.getText() : "No text result");
            
            JScrollPane scrollPane = new JScrollPane(textArea);
            content.add(scrollPane, BorderLayout.CENTER);
            
            // Add apply button if there are suggestions
            if (result.getSuggestions() != null && !result.getSuggestions().isEmpty()) {
                JButton applyButton = new JButton("Apply to Editor");
                applyButton.addActionListener(e -> {
                    applyCodeSuggestion(result.getSuggestions().get(0));
                    resultDialog.dispose();
                });
                
                JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
                buttonPanel.add(applyButton);
                content.add(buttonPanel, BorderLayout.SOUTH);
            }
            
            JButton closeButton = new JButton("Close");
            closeButton.addActionListener(e -> resultDialog.dispose());
            
            JPanel closePanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
            closePanel.add(closeButton);
            
            if (result.getSuggestions() == null || result.getSuggestions().isEmpty()) {
                content.add(closePanel, BorderLayout.SOUTH);
            }
            
            resultDialog.setContentPane(content);
            resultDialog.setVisible(true);
        }
        
        private void applyCodeSuggestion(CodeSuggestion suggestion) {
            if (suggestion == null) return;
            
            int offset = suggestion.getOffset() >= 0 ? suggestion.getOffset() : 
                        editor.getCaretModel().getOffset();
            
            if (suggestion.isReplaceSelection() && editor.getSelectionModel().hasSelection()) {
                editor.getDocument().replaceString(
                    editor.getSelectionModel().getSelectionStart(),
                    editor.getSelectionModel().getSelectionEnd(),
                    suggestion.getCode()
                );
            } else {
                editor.getDocument().insertString(offset, suggestion.getCode());
            }
        }
    }
}