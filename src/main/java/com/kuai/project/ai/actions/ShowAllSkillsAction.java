package com.kuai.project.ai.actions;

import com.intellij.openapi.actionSystem.*;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.project.Project;
import com.intellij.psi.PsiDocumentManager;
import com.intellij.psi.PsiFile;
import com.kuai.project.ai.skills.*;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Action that shows all skills in a submenu
 */
public class ShowAllSkillsAction extends ActionGroup {
    
    @NotNull
    @Override
    public AnAction[] getChildren(@Nullable AnActionEvent e) {
        if (e == null) return EMPTY_ARRAY;
        
        Project project = e.getProject();
        Editor editor = e.getData(CommonDataKeys.EDITOR);
        
        if (project == null || editor == null) {
            return EMPTY_ARRAY;
        }
        
        SkillManager skillManager = project.getService(SkillManager.class);
        List<SkillManager.SkillMetadata> allSkills = skillManager.getAllSkillMetadata();
        
        // Build context for applicability check
        PsiFile psiFile = PsiDocumentManager.getInstance(project).getPsiFile(editor.getDocument());
        String selectedText = editor.getSelectionModel().getSelectedText();
        
        SkillContext context = new SkillContext.Builder(project)
            .withEditor(editor)
            .withPsiFile(psiFile)
            .withSelectedText(selectedText)
            .build();
        
        List<AnAction> actions = new ArrayList<>();
        
        // Add all applicable skills directly (simpler approach)
        for (SkillManager.SkillMetadata meta : allSkills) {
            Skill skill = skillManager.loadSkill(meta.getId());
            if (skill != null && skill.isApplicable(context)) {
                actions.add(new ShowSkillsAction(meta.getId(), meta.getName()));
            }
        }
        
        return actions.toArray(new AnAction[0]);
    }
}