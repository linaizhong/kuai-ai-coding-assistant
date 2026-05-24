package com.kuai.project.ai.ui;

import com.intellij.openapi.project.Project;
import com.intellij.ui.components.*;
import com.kuai.project.ai.services.ConversationManager;
import com.kuai.project.ai.services.TemplateManager;
import com.kuai.project.ai.services.llm.StreamController;

import javax.swing.*;
import javax.swing.text.DefaultCaret;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import java.awt.*;
import java.awt.event.ActionEvent;

/**
 * Enhanced Response Panel with conversation, template, LLM configuration, and stream control
 * Now includes Pause/Resume and Stop functionality
 */
public class EnhancedResponsePanel extends JPanel {
    
    private final Project project;
    private final ConversationManager conversationManager;
    private final TemplateManager templateManager;
    
    private JTextPane responseArea;
    private JBScrollPane scrollPane;
    private JBTextArea requestInputArea;
    private JButton sendStopButton;  // Flips between Send and Stop
    private JButton pauseResumeButton;  // Flips between Pause and Resume
    private JButton settingsButton;
    private JLabel statusLabel;
    private JBCheckBox includeContextCheckbox;
    private JBCheckBox saveToHistoryCheckbox;
    private RequestListener requestListener;
    private StopListener stopListener;
    private StreamController streamController;
    
    
    // Configuration values from LLMConfigDialog
    private double temperature = 0.7;
    private int maxTokens = 2000;
    private boolean streamingEnabled = true;
    
    public interface RequestListener {
        void onRequest(String requestText, boolean includeContext);
    }
    
    public interface StopListener {
        void onStop();
    }
    
    public EnhancedResponsePanel(Project project) {
        this.project = project;
        this.conversationManager = new ConversationManager(project);
        this.templateManager = new TemplateManager(project);
        
        setLayout(new BorderLayout());
        initComponents();
    }
    
    private void initComponents() {
        // Main response area
        responseArea = new JTextPane();
        responseArea.setEditable(false);
        responseArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
        responseArea.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        // Auto-scroll to bottom
        DefaultCaret caret = (DefaultCaret) responseArea.getCaret();
        caret.setUpdatePolicy(DefaultCaret.ALWAYS_UPDATE);
        
        scrollPane = new JBScrollPane(responseArea);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);
        
        // Bottom panel for request input
        JPanel bottomPanel = new JPanel(new BorderLayout());
        bottomPanel.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));
        
        // Toolbar
        JPanel toolbarPanel = createToolbar();
        
        // Status label
        statusLabel = new JLabel("Ready");
        statusLabel.setForeground(Color.GRAY);
        statusLabel.setBorder(BorderFactory.createEmptyBorder(0, 5, 5, 5));
        
        // Request input area
        JPanel inputPanel = new JPanel(new BorderLayout(5, 5));
        
        JLabel requestLabel = new JLabel("Prompt:");
        requestLabel.setBorder(BorderFactory.createEmptyBorder(0, 0, 5, 0));
        
        requestInputArea = new JBTextArea();
        requestInputArea.setRows(4);
        requestInputArea.setLineWrap(true);
        requestInputArea.setWrapStyleWord(true);
        requestInputArea.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        requestInputArea.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(Color.GRAY),
            BorderFactory.createEmptyBorder(5, 5, 5, 5)
        ));
        
        // Key binding for Ctrl+Enter to send
        requestInputArea.getInputMap().put(
            KeyStroke.getKeyStroke("control ENTER"), "send");
        requestInputArea.getActionMap().put("send", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                handleSendStop();
            }
        });
        
        JScrollPane inputScrollPane = new JBScrollPane(requestInputArea);
        inputScrollPane.setPreferredSize(new Dimension(300, 100));
        
        // Options panel
        JPanel optionsPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 5));
        
        includeContextCheckbox = new JBCheckBox("Include context", true);
        includeContextCheckbox.setToolTipText("Include conversation history in the request");
        
        saveToHistoryCheckbox = new JBCheckBox("Save to history", true);
        saveToHistoryCheckbox.setToolTipText("Save this conversation to history");
        
        optionsPanel.add(includeContextCheckbox);
        optionsPanel.add(saveToHistoryCheckbox);
        
        // Button panel with control buttons
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 5));
        
        JButton clearButton = new JButton("Clear");
        clearButton.addActionListener(e -> clear());
        
        // Pause/Resume button
        pauseResumeButton = new JButton("Pause");
        pauseResumeButton.setEnabled(false);
        pauseResumeButton.setToolTipText("Pause the streaming response");
        pauseResumeButton.addActionListener(e -> handlePauseResume());
        
        // Send/Stop button
        sendStopButton = new JButton("Send (Ctrl+Enter)");
        sendStopButton.setToolTipText("Send the request to AI");
        sendStopButton.addActionListener(e -> handleSendStop());
        
        buttonPanel.add(clearButton);
        buttonPanel.add(pauseResumeButton);
        buttonPanel.add(sendStopButton);
        
        // Combine options and buttons
        JPanel bottomControls = new JPanel(new BorderLayout());
        bottomControls.add(optionsPanel, BorderLayout.WEST);
        bottomControls.add(buttonPanel, BorderLayout.EAST);
        
        inputPanel.add(requestLabel, BorderLayout.NORTH);
        inputPanel.add(inputScrollPane, BorderLayout.CENTER);
        inputPanel.add(bottomControls, BorderLayout.SOUTH);
        
        bottomPanel.add(toolbarPanel, BorderLayout.NORTH);
        bottomPanel.add(statusLabel, BorderLayout.CENTER);
        bottomPanel.add(inputPanel, BorderLayout.SOUTH);
        
        // Add all components
        add(scrollPane, BorderLayout.CENTER);
        add(bottomPanel, BorderLayout.SOUTH);
    }
    
    /**
     * Handle Send/Stop button click
     */
    private void handleSendStop() {
        if (sendStopButton.getText().startsWith("Send")) {
            // Send action
            sendRequest();
        } else {
            // Stop action
            if (streamController != null) {
                streamController.stop();
            }
            if (stopListener != null) {
                stopListener.onStop();
            }
        }
    }

    /**
     * Handle Pause/Resume button click
     */
    private void handlePauseResume() {
        if (streamController == null) {
            return;
        }
        
        if (pauseResumeButton.getText().equals("Pause")) {
            streamController.pause();
            pauseResumeButton.setText("Resume");
            pauseResumeButton.setToolTipText("Resume the streaming response");
            showStatus("Paused", Color.ORANGE);
        } else {
            streamController.resume();
            pauseResumeButton.setText("Pause");
            pauseResumeButton.setToolTipText("Pause the streaming response");
            showStatus("Resumed", Color.BLUE);
        }
    }

    /**
     * Set the stream controller
     */
    public void setStreamController(StreamController controller) {
        this.streamController = controller;
        
        // Set up state listener
        if (controller != null) {
            controller.setStateListener((oldState, newState) -> {
                SwingUtilities.invokeLater(() -> updateButtonStates(newState));
            });
        }
    }

    /**
     * Update button states based on stream state
     */
    private void updateButtonStates(StreamController.State state) {
        switch (state) {
            case IDLE:
                sendStopButton.setText("Send (Ctrl+Enter)");
                sendStopButton.setEnabled(true);
                sendStopButton.setToolTipText("Send the request to AI");
                pauseResumeButton.setEnabled(false);
                pauseResumeButton.setText("Pause");
                requestInputArea.setEnabled(true);
                includeContextCheckbox.setEnabled(true);
                saveToHistoryCheckbox.setEnabled(true);
                showStatus("Ready", Color.GRAY);
                break;
                
            case RUNNING:
                sendStopButton.setText("Stop");
                sendStopButton.setEnabled(true);
                sendStopButton.setToolTipText("Stop the streaming response");
                pauseResumeButton.setEnabled(true);
                pauseResumeButton.setText("Pause");
                pauseResumeButton.setToolTipText("Pause the streaming response");
                requestInputArea.setEnabled(false);
                includeContextCheckbox.setEnabled(false);
                saveToHistoryCheckbox.setEnabled(false);
                showStatus("Generating...", Color.BLUE);
                break;
                
            case PAUSED:
                sendStopButton.setText("Stop");
                sendStopButton.setEnabled(true);
                pauseResumeButton.setEnabled(true);
                pauseResumeButton.setText("Resume");
                pauseResumeButton.setToolTipText("Resume the streaming response");
                showStatus("Paused", Color.ORANGE);
                break;
                
            case STOPPED:
                sendStopButton.setText("Send (Ctrl+Enter)");
                sendStopButton.setEnabled(true);
                pauseResumeButton.setEnabled(false);
                pauseResumeButton.setText("Pause");
                requestInputArea.setEnabled(true);
                includeContextCheckbox.setEnabled(true);
                saveToHistoryCheckbox.setEnabled(true);
                showStatus("Stopped", Color.RED);
                break;
                
            case COMPLETED:
                sendStopButton.setText("Send (Ctrl+Enter)");
                sendStopButton.setEnabled(true);
                pauseResumeButton.setEnabled(false);
                pauseResumeButton.setText("Pause");
                requestInputArea.setEnabled(true);
                includeContextCheckbox.setEnabled(true);
                saveToHistoryCheckbox.setEnabled(true);
                requestInputArea.requestFocusInWindow();
                showStatus("Completed", Color.GREEN);
                break;
                
            case ERROR:
                sendStopButton.setText("Send (Ctrl+Enter)");
                sendStopButton.setEnabled(true);
                pauseResumeButton.setEnabled(false);
                pauseResumeButton.setText("Pause");
                requestInputArea.setEnabled(true);
                includeContextCheckbox.setEnabled(true);
                saveToHistoryCheckbox.setEnabled(true);
                showStatus("Error", Color.RED);
                break;
        }
    }
    
    private JPanel createToolbar() {
        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 5));
        
        // Settings button
        settingsButton = new JButton("⚙️ Settings");
        settingsButton.setToolTipText("Configure AI model and generation parameters");
        settingsButton.addActionListener(e -> showSettings());
        
        JButton newConvButton = new JButton("🆕 New");
        newConvButton.setToolTipText("Start a new conversation");
        newConvButton.addActionListener(e -> startNewConversation());
        
        JButton saveButton = new JButton("💾 Save");
        saveButton.setToolTipText("Save current conversation");
        saveButton.addActionListener(e -> saveConversation());
        
        JButton exportButton = new JButton("📤 Export");
        exportButton.setToolTipText("Export conversation to markdown");
        exportButton.addActionListener(e -> exportConversation());
        
        toolbar.add(settingsButton);
        toolbar.add(new JSeparator(SwingConstants.VERTICAL));
        toolbar.add(newConvButton);
        toolbar.add(saveButton);
        toolbar.add(exportButton);
        
        return toolbar;
    }
    
    private void showSettings() {
        LLMConfigDialog dialog = new LLMConfigDialog(
            SwingUtilities.getWindowAncestor(this),
            project
        );
        dialog.setVisible(true);
        
        if (dialog.isOkPressed()) {
            temperature = dialog.getTemperature();
            maxTokens = dialog.getMaxTokens();
            streamingEnabled = dialog.isStreamingEnabled();
            showStatus("Settings updated", Color.GREEN);
        }
    }
    
    
    
    private void loadConversation(ConversationManager.Conversation conversation) {
        StringBuilder content = new StringBuilder();
        content.append("=== ").append(conversation.getTitle()).append(" ===\n\n");
        
        for (ConversationManager.Message msg : conversation.getMessages()) {
            content.append(msg.getRole().toUpperCase()).append(":\n");
            content.append(msg.getContent()).append("\n\n");
        }
        
        responseArea.setText("");
        appendText(content.toString());
        showStatus("Loaded: " + conversation.getTitle(), Color.GREEN);
    }
    
    private void startNewConversation() {
        String title = JOptionPane.showInputDialog(this, 
            "Enter conversation title:", 
            "New Conversation", 
            JOptionPane.PLAIN_MESSAGE);
        
        if (title != null && !title.trim().isEmpty()) {
            conversationManager.startNewConversation(title.trim());
            clear();
            showStatus("Started new conversation: " + title, Color.GREEN);
        }
    }
    
    private void saveConversation() {
        if (conversationManager.getCurrentConversation() == null) {
            startNewConversation();
            return;
        }
        
        try {
            conversationManager.saveConversation();
            showStatus("Conversation saved", Color.GREEN);
        } catch (Exception ex) {
            showError("Failed to save conversation: " + ex.getMessage());
        }
    }
    
    private void exportConversation() {
        ConversationManager.Conversation current = conversationManager.getCurrentConversation();
        if (current == null) {
            JOptionPane.showMessageDialog(this,
                "No active conversation to export",
                "Export", JOptionPane.WARNING_MESSAGE);
            return;
        }
        
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle("Export Conversation");
        fileChooser.setSelectedFile(new java.io.File(
            current.getTitle().replaceAll("[^a-zA-Z0-9.-]", "_") + ".md"));
        
        if (fileChooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            try {
                String markdown = conversationManager.exportToMarkdown(current);
                java.nio.file.Files.write(
                    fileChooser.getSelectedFile().toPath(),
                    markdown.getBytes()
                );
                showStatus("Conversation exported", Color.GREEN);
            } catch (Exception ex) {
                showError("Failed to export: " + ex.getMessage());
            }
        }
    }
    
    private void sendRequest() {
        if (requestListener != null) {
            String requestText = requestInputArea.getText().trim();
            boolean includeContext = includeContextCheckbox.isSelected();
            
            if (!requestText.isEmpty()) {
                // Add to conversation history if enabled
                if (saveToHistoryCheckbox.isSelected()) {
                    conversationManager.addUserMessage(requestText);
                }

                // Display user request right-aligned
                appendUserRequest(requestText);
                requestInputArea.setText("");
                requestListener.onRequest(requestText, includeContext);
            } else {
                showStatus("Please enter a request", Color.ORANGE);
            }
        }
    }
    
    public void appendText(String text) {
        SwingUtilities.invokeLater(() -> {
            try {
                StyledDocument doc = responseArea.getStyledDocument();
                SimpleAttributeSet attrs = new SimpleAttributeSet();
                StyleConstants.setFontSize(attrs, 12);
                StyleConstants.setBold(attrs, false);
                StyleConstants.setForeground(attrs, UIManager.getColor("TextArea.foreground"));
                int start = doc.getLength();
                doc.insertString(start, text, attrs);
                responseArea.setCaretPosition(doc.getLength());
            } catch (Exception ex) { /* ignore */ }
        });
    }

    /** Append a user request in blue with larger font, left-aligned */
    private void appendUserRequest(String text) {
        SwingUtilities.invokeLater(() -> {
            try {
                StyledDocument doc = responseArea.getStyledDocument();
                SimpleAttributeSet attrs = new SimpleAttributeSet();
                StyleConstants.setFontSize(attrs, 14);
                StyleConstants.setBold(attrs, true);
                StyleConstants.setForeground(attrs, new Color(30, 100, 200));
                String bubble = "\n" + text + "\n";
                int start = doc.getLength();
                doc.insertString(start, bubble, attrs);
                responseArea.setCaretPosition(doc.getLength());
            } catch (Exception ex) { /* ignore */ }
        });
    }
    
    public void setText(String text) {
        SwingUtilities.invokeLater(() -> {
            responseArea.setText("");
            appendText(text);
        });
    }
    
    /**
     * Add an assistant response to the conversation
     */
    public void addAssistantResponse(String response) {
        // Add to conversation history if enabled
        if (saveToHistoryCheckbox.isSelected()) {
            conversationManager.addAssistantMessage(response);
        }
        
        // Display in UI
        appendText(response);
    }
    
    public void clear() {
        responseArea.setText("");
        showStatus("Cleared", Color.GRAY);
    }
    
    public String getText() {
        return responseArea.getText();
    }
    
    public void showLoading() {
        setText("Loading... Please wait while connecting to AI model.\n\n");
        showStatus("Connecting to AI...", Color.BLUE);
    }
    
    public void showError(String errorMessage) {
        setText("Error:\n" + errorMessage + "\n\n");
        showStatus("Error: " + errorMessage, Color.RED);
        if (streamController != null) {
            streamController.error();
        }
    }
    
    public void setRequestListener(RequestListener listener) {
        this.requestListener = listener;
    }
    
    public void setStopListener(StopListener listener) {
        this.stopListener = listener;
    }
    
    @Deprecated
    public void setRequestEnabled(boolean enabled) {
        sendStopButton.setEnabled(enabled);
    }
    
    public String getRequestInput() {
        return requestInputArea.getText();
    }
    
    public void clearRequestInput() {
        requestInputArea.setText("");
    }
    
    private void showStatus(String message, Color color) {
        SwingUtilities.invokeLater(() -> {
            statusLabel.setText(message);
            statusLabel.setForeground(color);
        });
    }
    
    public boolean getIncludeContext() {
        return includeContextCheckbox.isSelected();
    }
    
    public boolean getSaveToHistory() {
        return saveToHistoryCheckbox.isSelected();
    }
    
    public double getTemperature() {
        return temperature;
    }
    
    public int getMaxTokens() {
        return maxTokens;
    }
    
    public boolean isStreamingEnabled() {
        return streamingEnabled;
    }
    
    public ConversationManager getConversationManager() {
        return conversationManager;
    }
    
    public TemplateManager getTemplateManager() {
        return templateManager;
    }
}