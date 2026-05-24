package com.kuai.project.ai.debug.integration;

import com.intellij.icons.AllIcons;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.project.Project;
import com.kuai.project.ai.debug.DebugAssistantService;
import com.kuai.project.ai.debug.DebugToolbarAction;
import org.jetbrains.annotations.NotNull;

import javax.swing.*;

/**
 * Integration helpers for adding debug functionality to existing UI components
 */
public class DebugIntegrationHelper {
    
    /**
     * Create a debug button for AI Chat toolbar
     */
    public static JButton createDebugButton(Project project) {
        JButton debugButton = new JButton("🐛");
        debugButton.setToolTipText("Debug This - Analyze and fix errors with AI");
        debugButton.addActionListener(e -> {
            DebugToolbarAction action = new DebugToolbarAction();
            action.actionPerformed(
                new AnActionEvent(null, 
                    com.intellij.openapi.actionSystem.DataContext.EMPTY_CONTEXT,
                    "",
                    action.getTemplatePresentation(),
                    com.intellij.openapi.actionSystem.ActionManager.getInstance(),
                    0)
            );
        });
        return debugButton;
    }
    
    /**
     * Create an action for main toolbar
     */
    public static AnAction createDebugAction() {
        return new AnAction("Debug This", 
                           "Analyze and fix errors with AI", 
                           AllIcons.Debugger.Console) {
            @Override
            public void actionPerformed(@NotNull AnActionEvent e) {
                DebugToolbarAction action = new DebugToolbarAction();
                action.actionPerformed(e);
            }
        };
    }
    
    /**
     * Check if debug assistant is available and enabled
     */
    public static boolean isDebugAssistantEnabled(Project project) {
        DebugAssistantService service = project.getService(DebugAssistantService.class);
        return service != null && service.isEnabled();
    }
    
    /**
     * Get debug statistics for display
     */
    public static String getDebugStatistics(Project project) {
        DebugAssistantService service = project.getService(DebugAssistantService.class);
        if (service == null) return "Debug Assistant not available";
        
        DebugAssistantService.DebugStatistics stats = service.getStatistics();
        return stats.toString();
    }
    
    /**
     * Create a menu item for context menus
     */
    public static JMenuItem createDebugMenuItem(Project project) {
        JMenuItem menuItem = new JMenuItem("🐛 Debug This");
        menuItem.addActionListener(e -> {
            DebugToolbarAction action = new DebugToolbarAction();
            action.actionPerformed(
                new AnActionEvent(null, 
                    com.intellij.openapi.actionSystem.DataContext.EMPTY_CONTEXT,
                    "",
                    action.getTemplatePresentation(),
                    com.intellij.openapi.actionSystem.ActionManager.getInstance(),
                    0)
            );
        });
        return menuItem;
    }
}