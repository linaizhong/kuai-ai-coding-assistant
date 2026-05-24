package com.kuai.project.ai.ui;

import com.intellij.ui.components.JBScrollPane;
import com.intellij.ui.components.JBTextArea;
import com.intellij.ui.components.JBCheckBox;

import javax.swing.*;
import javax.swing.text.DefaultCaret;
import java.awt.*;

/**
 * Panel to display streaming response from the AI model
 */
public class ResponsePanel extends JPanel {
    private JTextArea responseArea;
    private JBScrollPane scrollPane;
    private JBTextArea requestInputArea;
    private JButton requestButton;
    private JLabel statusLabel;
    private JBCheckBox includeContextCheckbox;
    private JBCheckBox includeChatContextCheckbox;
    private RequestListener requestListener;
    
    private static final boolean DEBUG = true; // Set to true for debugging

    public interface RequestListener {
        void onRequest(String requestText, boolean includeContext, boolean includeChatContext);
    }

    public ResponsePanel() {
        setLayout(new BorderLayout());
        initComponents();
    }

    private void initComponents() {
        // Main response area
        responseArea = new JTextArea();
        responseArea.setEditable(false);
        responseArea.setLineWrap(true);
        responseArea.setWrapStyleWord(true);
        responseArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
        responseArea.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        
        // Auto-scroll to bottom as new content arrives
        DefaultCaret caret = (DefaultCaret) responseArea.getCaret();
        caret.setUpdatePolicy(DefaultCaret.ALWAYS_UPDATE);

        scrollPane = new JBScrollPane(responseArea);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);
        
        // Bottom panel for request input
        JPanel bottomPanel = new JPanel(new BorderLayout());
        bottomPanel.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));
        
        // Status label for debugging
        statusLabel = new JLabel("Ready");
        statusLabel.setForeground(Color.GRAY);
        statusLabel.setBorder(BorderFactory.createEmptyBorder(0, 5, 5, 5));
        
        // Request input area
        JPanel inputPanel = new JPanel(new BorderLayout(5, 5));
        
        JLabel requestLabel = new JLabel("Additional Request:");
        requestLabel.setBorder(BorderFactory.createEmptyBorder(0, 0, 5, 0));
        
        requestInputArea = new JBTextArea();
        requestInputArea.setRows(3);
        requestInputArea.setLineWrap(true);
        requestInputArea.setWrapStyleWord(true);
        requestInputArea.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        requestInputArea.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(Color.GRAY),
            BorderFactory.createEmptyBorder(5, 5, 5, 5)
        ));
        
        JScrollPane inputScrollPane = new JBScrollPane(requestInputArea);
        inputScrollPane.setPreferredSize(new Dimension(300, 80));
        
        // Options panel with checkboxes
        JPanel optionsPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 5));
        includeContextCheckbox = new JBCheckBox("Include project context", true);
        includeContextCheckbox.setToolTipText("Include project configuration in the request");
        optionsPanel.add(includeContextCheckbox);
        
        includeChatContextCheckbox = new JBCheckBox("Include chat context", false);
        includeChatContextCheckbox.setToolTipText("Include prior conversation history in the request");
        optionsPanel.add(includeChatContextCheckbox);
        
        // Button panel with only Send Request button (REMOVED: Clear Response button)
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 5));
        
        // Request button
        requestButton = new JButton("Send Request");
        requestButton.addActionListener(e -> {
            if (requestListener != null) {
                String requestText = requestInputArea.getText().trim();
                boolean includeContext = includeContextCheckbox.isSelected();
                boolean includeChatContext = includeChatContextCheckbox.isSelected();
                if (!requestText.isEmpty()) {
                    logDebug("Send Request button clicked. Include context: " + includeContext + ", Include chat context: " + includeChatContext);
                    requestListener.onRequest(requestText, includeContext, includeChatContext);
                } else {
                    logDebug("Send Request button clicked but text is empty");
                    showStatus("Please enter a request", Color.ORANGE);
                }
            } else {
                logDebug("Send Request button clicked but listener is null!");
                showStatus("Error: Request listener not set", Color.RED);
            }
        });
        buttonPanel.add(requestButton);
        
        // Combine options and button panels
        JPanel bottomControls = new JPanel(new BorderLayout());
        bottomControls.add(optionsPanel, BorderLayout.WEST);
        bottomControls.add(buttonPanel, BorderLayout.EAST);
        
        inputPanel.add(requestLabel, BorderLayout.NORTH);
        inputPanel.add(inputScrollPane, BorderLayout.CENTER);
        inputPanel.add(bottomControls, BorderLayout.SOUTH);
        
        bottomPanel.add(statusLabel, BorderLayout.NORTH);
        bottomPanel.add(inputPanel, BorderLayout.CENTER);
        
        // Add all components
        add(scrollPane, BorderLayout.CENTER);
        add(bottomPanel, BorderLayout.SOUTH);
    }

    /**
     * Append text to the response area (for streaming)
     */
    public void appendText(String text) {
        SwingUtilities.invokeLater(() -> {
            logDebug("Appending text: " + (text.length() > 50 ? text.substring(0, 50) + "..." : text));
            responseArea.append(text);
            responseArea.setCaretPosition(responseArea.getDocument().getLength());
        });
    }

    /**
     * Set the entire text content
     */
    public void setText(String text) {
        SwingUtilities.invokeLater(() -> {
            responseArea.setText(text);
        });
    }

    /**
     * Clear all text from response area
     */
    public void clear() {
        SwingUtilities.invokeLater(() -> {
            logDebug("Clearing response area");
            responseArea.setText("");
            showStatus("Response cleared", Color.GRAY);
        });
    }

    /**
     * Get the current text
     */
    public String getText() {
        return responseArea.getText();
    }

    /**
     * Show loading indicator
     */
    public void showLoading() {
        setText("Loading... Please wait while connecting to AI model.\n\n");
        showStatus("Connecting to AI...", Color.BLUE);
    }

    /**
     * Show error message
     */
    public void showError(String errorMessage) {
        setText("Error:\n" + errorMessage + "\n\n");
        showStatus("Error: " + errorMessage, Color.RED);
    }

    /**
     * Set the request listener
     */
    public void setRequestListener(RequestListener listener) {
        logDebug("Request listener set: " + (listener != null));
        this.requestListener = listener;
    }

    /**
     * Enable or disable the request button
     */
    public void setRequestEnabled(boolean enabled) {
        logDebug("Setting request button enabled: " + enabled);
        requestButton.setEnabled(enabled);
        if (enabled) {
            showStatus("Ready", Color.GREEN);
        } else {
            showStatus("Processing...", Color.BLUE);
        }
    }

    /**
     * Get the request input text
     */
    public String getRequestInput() {
        return requestInputArea.getText();
    }

    /**
     * Clear the request input area
     */
    public void clearRequestInput() {
        requestInputArea.setText("");
    }
    
    /**
     * Show status message
     */
    private void showStatus(String message, Color color) {
        SwingUtilities.invokeLater(() -> {
            statusLabel.setText(message);
            statusLabel.setForeground(color);
        });
    }
    
    /**
     * Get whether to include context
     */
    public boolean getIncludeContext() {
        return includeContextCheckbox.isSelected();
    }
    
    /**
     * Get whether to include chat context
     */
    public boolean getIncludeChatContext() {
        return includeChatContextCheckbox.isSelected();
    }
    
    /**
     * Debug logging
     */
    private void logDebug(String message) {
        if (DEBUG) {
            System.out.println("[ResponsePanel DEBUG] " + message);
        }
    }
}