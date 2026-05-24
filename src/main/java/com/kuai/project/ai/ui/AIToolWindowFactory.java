package com.kuai.project.ai.ui;

import com.intellij.icons.AllIcons;
import com.intellij.openapi.actionSystem.*;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowFactory;
import com.intellij.ui.content.Content;
import com.intellij.ui.content.ContentFactory;
import com.intellij.ui.content.ContentManager;
import com.kuai.project.ai.deepseek.DeepSeekSessionPanel;
import com.kuai.project.ai.services.ConversationManager;
import com.kuai.project.ai.ui.skills.SkillsTabPanel;
import org.jetbrains.annotations.NotNull;

import javax.swing.*;
import java.awt.*;
import java.io.IOException;

/**
 * Enhanced Factory class for creating the AI Tool Window
 * Now includes AI Chat, Conversation History, and Template Browser
 */
public class AIToolWindowFactory implements ToolWindowFactory {

    @Override
    public void createToolWindowContent(@NotNull Project project, @NotNull ToolWindow toolWindow) {
        AIToolWindowContent toolWindowContent = new AIToolWindowContent(project, toolWindow);
        ContentFactory contentFactory = ContentFactory.getInstance();

        // Main welcome content
        Content welcomeContent = contentFactory.createContent(
            toolWindowContent.getContentPanel(),
            "Welcome",
            false
        );
        toolWindow.getContentManager().addContent(welcomeContent);

        // Unified AI Assistant tab (replaces separate AI Chat + New Project tabs)
        Content assistantContent = toolWindowContent.createAIAssistantTab();
        toolWindow.getContentManager().addContent(assistantContent);

        // Add Planning tab
        Content planningContent = toolWindowContent.createPlanningTab();
        toolWindow.getContentManager().addContent(planningContent);

        // Wire the shared ProjectConfigPanel from Planning tab → AI Chat panel
        toolWindowContent.wireSharedProjectConfigPanel();

        // Add Skills tab
        Content skillsContent = toolWindowContent.createSkillsTab();
        toolWindow.getContentManager().addContent(skillsContent);

        // Add Template Browser tab
        Content templatesContent = toolWindowContent.createTemplatesTab();
        toolWindow.getContentManager().addContent(templatesContent);
        
        // ===== NEW: Add DeepSeek Sessions tab =====
        Content deepseekContent = toolWindowContent.createDeepSeekSessionsTab();
        toolWindow.getContentManager().addContent(deepseekContent);
    }

    /**
     * Inner class to manage the tool window content
     */
    private static class AIToolWindowContent {
        private final JPanel contentPanel;
        private final Project project;
        private final ToolWindow toolWindow;
        private final ContentManager contentManager;
        private AIAssistantPanel assistantPanel;
        private ProjectPlanningPanel planningPanel;
        private SkillsTabPanel skillsPanel;
        private ConversationPanel conversationPanel;
        private TemplatePanel templatePanel;
        // ===== NEW: DeepSeek panel reference =====
        private DeepSeekSessionPanel deepseekPanel;

        public AIToolWindowContent(Project project, ToolWindow toolWindow) {
            this.project = project;
            this.toolWindow = toolWindow;
            this.contentManager = toolWindow.getContentManager();
            this.contentPanel = new JPanel(new BorderLayout());
            
            initContent();
        }

        private void initContent() {
            // Create toolbar with multiple actions
            JPanel toolbarPanel = createToolbar();
            contentPanel.add(toolbarPanel, BorderLayout.NORTH);

            // Add welcome message
            JPanel welcomePanel = createWelcomePanel();
            contentPanel.add(welcomePanel, BorderLayout.CENTER);
        }

        private JPanel createToolbar() {
            JPanel toolbar = new JPanel(new BorderLayout());
            toolbar.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));

            DefaultActionGroup actionGroup = new DefaultActionGroup();
            actionGroup.add(new OpenChatAction());
            
            ActionToolbar actionToolbar = ActionManager.getInstance()
                    .createActionToolbar("AIToolWindowToolbar", actionGroup, true);
            actionToolbar.setTargetComponent(contentPanel);
            
            toolbar.add(actionToolbar.getComponent(), BorderLayout.WEST);
            
            return toolbar;
        }

        private JPanel createWelcomePanel() {
            JPanel panel = new JPanel(new GridBagLayout());
            GridBagConstraints gbc = new GridBagConstraints();
            gbc.gridx = 0;
            gbc.gridy = 0;
            gbc.insets = new Insets(10, 10, 10, 10);

            JLabel welcomeLabel = new JLabel("<html><center>" +
                    "<h2>🤖 AI-Powered Project Assistant</h2>" +
                    "<p style='margin-top: 15px; font-size: 11px;'>Get started with these features:</p>" +
                    "<div style='margin-top: 20px; text-align: left;'>" +
                    "<p><b>💬 AI Chat</b> - Interactive conversation with AI assistant (includes conversation history)</p>" +
                    "<p><b>📋 Planning</b> - Interactive Q&A-based project planning</p>" +
                    "<p><b>🎯 Skills</b> - AI-powered skills for code generation, refactoring, and more</p>" +
                    "<p><b>📝 Templates</b> - Ready-to-use prompts for common tasks</p>" +
                    // ===== NEW: Add DeepSeek to welcome message =====
                    "<p><b>🧠 DeepSeek Sessions</b> - Intelligent session management with automatic summarization</p>" +
                    "</div>" +
                    "<p style='margin-top: 25px; font-size: 10px; color: gray;'>" +
                    "Use the tabs above to access each feature</p>" +
                    "</center></html>");
            welcomeLabel.setHorizontalAlignment(SwingConstants.CENTER);
            
            panel.add(welcomeLabel, gbc);
            
            return panel;
        }

        public JPanel getContentPanel() {
            return contentPanel;
        }

        /**
         * Create unified AI Assistant tab (replaces AI Chat + New Project tabs)
         */
        private Content createAIAssistantTab() {
            assistantPanel = new AIAssistantPanel(project);

            ContentFactory contentFactory = ContentFactory.getInstance();
            Content content = contentFactory.createContent(assistantPanel, "🤖 AI Chat", false);
            content.setCloseable(false);

            return content;
        }

        /**
         * Wire the shared ProjectConfigPanel from the Planning tab into the AI Chat panel.
         * Must be called after both createAIAssistantTab() and createPlanningTab() have run.
         */
        private void wireSharedProjectConfigPanel() {
            if (assistantPanel != null && planningPanel != null) {
                assistantPanel.setProjectConfigPanel(planningPanel.getProjectConfigPanel());
            }
        }

        /**
         * Create Skills tab
         */
        private Content createSkillsTab() {
            skillsPanel = new SkillsTabPanel(project);
            
            ContentFactory contentFactory = ContentFactory.getInstance();
            Content content = contentFactory.createContent(skillsPanel, "🎯 Skills", false);
            content.setCloseable(false);
            
            return content;
        }

        /**
         * Create Planning tab
         */
        private Content createPlanningTab() {
            planningPanel = new ProjectPlanningPanel(project);

            ContentFactory contentFactory = ContentFactory.getInstance();
            Content content = contentFactory.createContent(planningPanel, "📋 Project Planning", false);
            content.setCloseable(false);

            return content;
        }

        /**
         * Create Template Browser tab
         */
        private Content createTemplatesTab() {
            templatePanel = new TemplatePanel(project);
            
            // Set up listener to use templates in chat
            templatePanel.setSelectionListener(renderedPrompt -> {
                if (assistantPanel != null) {
                    assistantPanel.setRequestInput(renderedPrompt);
                }
                switchToAssistantTab();
            });
            
            ContentFactory contentFactory = ContentFactory.getInstance();
            Content content = contentFactory.createContent(templatePanel, "📝 Templates", false);
            content.setCloseable(false);
            
            return content;
        }
        
        // ===== NEW: Create DeepSeek Sessions tab =====
        private Content createDeepSeekSessionsTab() {
            deepseekPanel = new DeepSeekSessionPanel(project);
            
            ContentFactory contentFactory = ContentFactory.getInstance();
            Content content = contentFactory.createContent(deepseekPanel, "🧠 DeepSeek Sessions", false);
            content.setCloseable(false);
            
            return content;
        }
        
        /**
         * Switch to AI Assistant tab
         */
        private void switchToAssistantTab() {
            for (Content content : contentManager.getContents()) {
                if (content.getDisplayName().contains("AI Chat")) {
                    contentManager.setSelectedContent(content);
                    break;
                }
            }
        }
        
        /**
         * Action to open AI Assistant tab
         */
        private class OpenChatAction extends AnAction {
            public OpenChatAction() {
                super("AI Assistant",
                      "Open AI Assistant",
                      AllIcons.Toolwindows.ToolWindowMessages);
            }

            @Override
            public void actionPerformed(@NotNull AnActionEvent e) {
                switchToAssistantTab();
            }
        }

    }
}