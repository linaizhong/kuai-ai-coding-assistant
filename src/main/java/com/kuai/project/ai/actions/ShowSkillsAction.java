package com.kuai.project.ai.actions;

import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.CommonDataKeys;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.Messages;
import com.intellij.psi.PsiDocumentManager;
import com.intellij.psi.PsiFile;
import com.kuai.project.ai.skills.*;
import com.kuai.project.ai.services.llm.StreamController;
import org.jetbrains.annotations.NotNull;

import javax.swing.*;
import java.awt.*;

/**
 * Action for executing a specific skill directly
 */
public class ShowSkillsAction extends AnAction {
    
    private final String skillId;
    
    public ShowSkillsAction(String skillId, String name) {
        super(name);
        this.skillId = skillId;
    }
    
    @Override
    public void actionPerformed(@NotNull AnActionEvent e) {
        Project project = e.getProject();
        Editor editor = e.getData(CommonDataKeys.EDITOR);
        
        if (project == null || editor == null) return;
        
        SkillManager skillManager = project.getService(SkillManager.class);
        Skill skill = skillManager.loadSkill(skillId);
        
        if (skill == null) return;
        
        // Build context
        PsiFile psiFile = PsiDocumentManager.getInstance(project).getPsiFile(editor.getDocument());
        String selectedText = editor.getSelectionModel().getSelectedText();
        
        SkillContext context = new SkillContext.Builder(project)
            .withEditor(editor)
            .withPsiFile(psiFile)
            .withSelectedText(selectedText)
            .build();
        
        // Execute
        executeSkill(editor, skill, context);
    }
    
    private void executeSkill(Editor editor, Skill skill, SkillContext context) {
        // Show progress in status bar or simple message
        Messages.showInfoMessage(editor.getComponent(), 
            "Executing " + skill.getName() + "...", 
            "Kuai AI Coding");
        
        skill.execute(context, new StreamController())
            .thenAccept(result -> {
                SwingUtilities.invokeLater(() -> {
                    showResult(editor, result, skill);
                });
            })
            .exceptionally(error -> {
                SwingUtilities.invokeLater(() -> {
                    Messages.showErrorDialog(editor.getComponent(), 
                        "Error: " + error.getMessage(), 
                        "Skill Execution Failed");
                });
                return null;
            });
    }
    
    private void showResult(Editor editor, SkillResult result, Skill skill) {
        JDialog dialog = new JDialog();
        dialog.setTitle(skill.getName() + " - Result");
        dialog.setModal(false);
        dialog.setSize(600, 400);
        dialog.setLocationRelativeTo(editor.getComponent());
        
        JPanel content = new JPanel(new BorderLayout());
        content.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        
        JTextArea textArea = new JTextArea();
        textArea.setEditable(false);
        textArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
        textArea.setText(result.getText());
        
        JScrollPane scrollPane = new JScrollPane(textArea);
        content.add(scrollPane, BorderLayout.CENTER);
        
        // Add apply button if there are suggestions
        if (!result.getSuggestions().isEmpty()) {
            JButton applyButton = new JButton("Apply to Editor");
            applyButton.addActionListener(e -> {
                applyCodeSuggestion(editor, result.getSuggestions().get(0));
                dialog.dispose();
            });
            
            JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
            buttonPanel.add(applyButton);
            content.add(buttonPanel, BorderLayout.SOUTH);
        }
        
        dialog.setContentPane(content);
        dialog.setVisible(true);
    }
    
    private void applyCodeSuggestion(Editor editor, CodeSuggestion suggestion) {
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
    
    @Override
    public void update(@NotNull AnActionEvent e) {
        Project project = e.getProject();
        Editor editor = e.getData(CommonDataKeys.EDITOR);
        
        if (project == null || editor == null) {
            e.getPresentation().setEnabledAndVisible(false);
            return;
        }
        
        SkillManager skillManager = project.getService(SkillManager.class);
        Skill skill = skillManager.loadSkill(skillId);
        
        if (skill == null) {
            e.getPresentation().setEnabledAndVisible(false);
            return;
        }
        
        // Build context to check applicability
        PsiFile psiFile = PsiDocumentManager.getInstance(project).getPsiFile(editor.getDocument());
        String selectedText = editor.getSelectionModel().getSelectedText();
        
        SkillContext context = new SkillContext.Builder(project)
            .withEditor(editor)
            .withPsiFile(psiFile)
            .withSelectedText(selectedText)
            .build();
        
        e.getPresentation().setEnabledAndVisible(skill.isApplicable(context));
    }
}