package com.kuai.project.ai.deepseek;

import com.intellij.notification.Notification;
import com.intellij.notification.NotificationAction;
import com.intellij.notification.NotificationGroupManager;
import com.intellij.notification.NotificationType;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.popup.Balloon;
import com.intellij.openapi.ui.popup.JBPopupFactory;
import com.intellij.ui.JBColor;
import com.intellij.ui.components.JBLabel;
import org.jetbrains.annotations.NotNull;

import javax.swing.*;
import java.awt.*;

/**
 * Manages notifications and user prompts for DeepSeek session management
 */
public class DeepSeekNotifications {
    
    private static final String NOTIFICATION_GROUP_ID = "AI.DeepSeek.Session";
    
    /**
     * Show a notification when approaching token limit
     */
    public static void notifyTokenLimitApproaching(Project project, 
                                                    String moduleName, 
                                                    int currentTokens, 
                                                    int maxTokens,
                                                    Runnable onSummarize,
                                                    Runnable onSwitch) {
        double percent = (currentTokens * 100.0) / maxTokens;
        String message = String.format(
            "⚠️ DeepSeek Session: '%s' is approaching token limit (%.1f%% of %dK).\n" +
            "Consider generating a summary or switching to a new module.",
            moduleName, percent, maxTokens / 1000
        );
        
        Notification notification = NotificationGroupManager.getInstance()
            .getNotificationGroup(NOTIFICATION_GROUP_ID)
            .createNotification(message, NotificationType.WARNING);
        
        notification.addAction(NotificationAction.createSimple(
            "Generate Summary", 
            () -> {
                notification.expire();
                onSummarize.run();
            }
        ));
        
        notification.addAction(NotificationAction.createSimple(
            "New Module",
            () -> {
                notification.expire();
                onSwitch.run();
            }
        ));
        
        notification.notify(project);
    }
    
    /**
     * Show a notification when a summary is generated
     */
    public static void notifySummaryGenerated(Project project, String moduleName, String summaryPath) {
        String message = String.format(
            "✅ DeepSeek: Summary generated for '%s'\nSaved to: %s",
            moduleName, summaryPath
        );
        
        Notification notification = NotificationGroupManager.getInstance()
            .getNotificationGroup(NOTIFICATION_GROUP_ID)
            .createNotification(message, NotificationType.INFORMATION);
        
        notification.addAction(NotificationAction.createSimple(
            "View Summary",
            () -> {
                // TODO: Open summary file in editor
                notification.expire();
            }
        ));
        
        notification.notify(project);
    }
    
    /**
     * Show a notification when a decision is recorded
     */
    public static void notifyDecisionRecorded(Project project, String decisionTitle) {
        String message = String.format(
            "📝 DeepSeek: Decision recorded - '%s'",
            decisionTitle
        );
        
        NotificationGroupManager.getInstance()
            .getNotificationGroup(NOTIFICATION_GROUP_ID)
            .createNotification(message, NotificationType.INFORMATION)
            .notify(project);
    }
    
    /**
     * Show a balloon tip suggesting to start a new module
     */
    public static void showNewModuleSuggestion(Project project, JComponent component) {
        JBLabel label = new JBLabel(
            "<html><b>💡 DeepSeek Tip</b><br>" +
            "Start a new module for focused development:<br>" +
            "• Database Design<br>" +
            "• User Authentication<br>" +
            "• API Development<br>" +
            "• Frontend Components</html>"
        );
        label.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        
        JBPopupFactory.getInstance()
            .createBalloonBuilder(label)
            .setFadeoutTime(8000)
            .setFillColor(JBColor.background())
            .setBorderColor(JBColor.border())
            .setShadow(true)
            .createBalloon()
            .showInCenterOf(component);
    }
    
    /**
     * Show confirmation dialog for switching modules
     */
    public static boolean confirmModuleSwitch(Project project, 
                                               String currentModule, 
                                               String newModule) {
        String message = String.format(
            "Switch from '%s' to '%s'?\n\n" +
            "Current module has %d messages and may need a summary.",
            currentModule, newModule, 0 // TODO: Get actual message count
        );
        
        int result = JOptionPane.showConfirmDialog(
            null,
            message,
            "Switch Module",
            JOptionPane.YES_NO_OPTION,
            JOptionPane.QUESTION_MESSAGE
        );
        
        return result == JOptionPane.YES_OPTION;
    }
    
    /**
     * Show a simple status balloon
     */
    public static void showStatus(Project project, JComponent component, String message, boolean success) {
        JBLabel label = new JBLabel(message);
        label.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        
        Color bg = success ? new Color(198, 239, 206) : new Color(255, 199, 206);
        
        JBPopupFactory.getInstance()
            .createBalloonBuilder(label)
            .setFadeoutTime(3000)
            .setFillColor(bg)
            .setBorderColor(success ? new Color(0, 128, 0) : Color.RED)
            .createBalloon()
            .showInCenterOf(component);
    }
}