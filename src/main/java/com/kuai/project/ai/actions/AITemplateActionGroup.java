package com.kuai.project.ai.actions;

import com.intellij.openapi.actionSystem.*;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.popup.JBPopupFactory;
import com.intellij.openapi.ui.popup.ListPopup;
import com.intellij.openapi.ui.popup.PopupStep;
import com.intellij.openapi.ui.popup.util.BaseListPopupStep;
import com.intellij.psi.PsiDocumentManager;
import com.intellij.psi.PsiFile;
import com.kuai.project.ai.services.TemplateManager;
import com.kuai.project.ai.services.llm.LLMService;
import com.kuai.project.ai.services.llm.LLMServiceFactory;
import com.kuai.project.ai.services.llm.StreamController;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.*;
import java.awt.*;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Action group that shows all templates in a flat list under the menu
 * All templates are visible directly without category submenus
 */
public class AITemplateActionGroup extends AnAction {

    @Override
    public void actionPerformed(@NotNull AnActionEvent e) {
        Project project = e.getProject();
        Editor editor = e.getData(CommonDataKeys.EDITOR);
        
        if (project == null || editor == null) {
            return;
        }
        
        // Get TemplateManager
        TemplateManager templateManager = new TemplateManager(project);
        
        // Get all templates
        List<TemplateManager.PromptTemplate> allTemplates = templateManager.getAllTemplates();
        
        if (allTemplates.isEmpty()) {
            JBPopupFactory.getInstance()
                .createMessage("No templates found")
                .showInBestPositionFor(editor);
            return;
        }
        
        // Create popup with all templates in a flat list
        ListPopup popup = JBPopupFactory.getInstance()
            .createListPopup(new TemplateListPopupStep(project, editor, templateManager, allTemplates));
        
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
     * Popup step for all templates in a flat list
     */
    private static class TemplateListPopupStep extends BaseListPopupStep<TemplateManager.PromptTemplate> {
        private final Project project;
        private final Editor editor;
        private final TemplateManager templateManager;
        
        public TemplateListPopupStep(Project project, Editor editor,
                                     TemplateManager templateManager,
                                     List<TemplateManager.PromptTemplate> templates) {
            super("Kuai AI Templates", templates);
            this.project = project;
            this.editor = editor;
            this.templateManager = templateManager;
        }
        
        @NotNull
        @Override
        public String getTextFor(TemplateManager.PromptTemplate value) {
            // Format: "📝 Template Name (Category)"
            return "📝 " + value.getName() + " (" + value.getCategory() + ")";
        }
        
        @Nullable
        @Override
        public Icon getIconFor(TemplateManager.PromptTemplate value) {
            return null; // You can add category-specific icons later
        }
        
        @Nullable
        public String getDescriptionFor(TemplateManager.PromptTemplate value) {
            return value.getDescription();
        }
        
        @Override
        public PopupStep onChosen(TemplateManager.PromptTemplate selected, boolean finalChoice) {
            if (selected == null) return FINAL_CHOICE;
            
            // Execute the template
            executeTemplate(project, editor, selected);
            
            return FINAL_CHOICE;
        }
        
        @Override
        public boolean isSpeedSearchEnabled() {
            return true; // Allow typing to search
        }
        
        @Override
        public boolean isAutoSelectionEnabled() {
            return false; // Don't auto-select
        }
        
        /**
         * Execute the selected template with auto-detected context
         */
        private void executeTemplate(Project project, Editor editor, TemplateManager.PromptTemplate template) {
            try {
                // Detect language from current file
                PsiFile psiFile = PsiDocumentManager.getInstance(project).getPsiFile(editor.getDocument());
                String language = psiFile != null ? psiFile.getLanguage().getID().toLowerCase() : "unknown";
                
                // Get selected text or whole file
                String selectedText = editor.getSelectionModel().getSelectedText();
                String code;
                if (selectedText != null && !selectedText.isEmpty()) {
                    code = selectedText;
                } else {
                    code = editor.getDocument().getText();
                }
                
                // Get file info
                String fileName = psiFile != null ? psiFile.getName() : "unknown";
                String filePath = psiFile != null && psiFile.getVirtualFile() != null ? 
                    psiFile.getVirtualFile().getPath() : "unknown";
                
                // Build parameter map with auto-detected values
                Map<String, String> parameters = new HashMap<>();
                parameters.put("language", language);
                parameters.put("code", code);
                parameters.put("fileName", fileName);
                parameters.put("filePath", filePath);
                
                // Add any template-specific default values
                parameters.putAll(template.getDefaultValues());
                
                // Render the template
                String prompt = template.render(parameters);
                
                // Show progress
                JBPopupFactory.getInstance()
                    .createMessage("Executing template: " + template.getName() + "...")
                    .showInBestPositionFor(editor);
                
                // Get LLM service
                LLMServiceFactory factory = new LLMServiceFactory(project);
                LLMService service = factory.getCurrentService();
                
                // Configure request
                LLMService.RequestConfig config = new LLMService.RequestConfig(
                    factory.getSelectedModel(service.getProvider()))
                    .temperature(0.7)
                    .maxTokens(4000)
                    .stream(true);
                
                StringBuilder fullResponse = new StringBuilder();
                
                // Execute
                service.generateStream(
                    prompt,
                    config,
                    chunk -> fullResponse.append(chunk),
                    () -> SwingUtilities.invokeLater(() -> {
                        showResult(project, editor, template, fullResponse.toString());
                    }),
                    error -> SwingUtilities.invokeLater(() -> {
                        JBPopupFactory.getInstance()
                            .createMessage("Error: " + error)
                            .showInBestPositionFor(editor);
                    })
                );
                
            } catch (Exception ex) {
                JBPopupFactory.getInstance()
                    .createMessage("Error: " + ex.getMessage())
                    .showInBestPositionFor(editor);
            }
        }
        
        /**
         * Show the template execution result
         */
        private void showResult(Project project, Editor editor, 
                               TemplateManager.PromptTemplate template, String response) {
            // Create result dialog
            JDialog dialog = new JDialog();
            dialog.setTitle(template.getName() + " - Result");
            dialog.setModal(false);
            dialog.setSize(600, 400);
            dialog.setLocationRelativeTo(editor.getComponent());
            
            JPanel content = new JPanel(new BorderLayout());
            content.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
            
            JTextArea textArea = new JTextArea();
            textArea.setEditable(false);
            textArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
            textArea.setText(response);
            
            JScrollPane scrollPane = new JScrollPane(textArea);
            content.add(scrollPane, BorderLayout.CENTER);
            
            // Add action buttons
            JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
            
            JButton insertButton = new JButton("Insert at Cursor");
            insertButton.addActionListener(e -> {
                insertAtCursor(editor, response);
                dialog.dispose();
            });
            
            JButton copyButton = new JButton("Copy to Clipboard");
            copyButton.addActionListener(e -> {
                copyToClipboard(response);
                JOptionPane.showMessageDialog(dialog, "Copied to clipboard!");
            });
            
            JButton closeButton = new JButton("Close");
            closeButton.addActionListener(e -> dialog.dispose());
            
            buttonPanel.add(insertButton);
            buttonPanel.add(copyButton);
            buttonPanel.add(closeButton);
            
            content.add(buttonPanel, BorderLayout.SOUTH);
            
            dialog.setContentPane(content);
            dialog.setVisible(true);
        }
        
        private void insertAtCursor(Editor editor, String text) {
            int offset = editor.getCaretModel().getOffset();
            editor.getDocument().insertString(offset, text);
        }
        
        private void copyToClipboard(String text) {
            java.awt.datatransfer.StringSelection selection = 
                new java.awt.datatransfer.StringSelection(text);
            java.awt.Toolkit.getDefaultToolkit().getSystemClipboard()
                .setContents(selection, selection);
        }
    }
}