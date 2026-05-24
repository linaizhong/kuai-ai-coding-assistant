package com.kuai.project.ai.ui;

import com.intellij.ide.util.PropertiesComponent;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.ComboBox;
import com.intellij.ui.components.JBLabel;
import com.intellij.ui.components.JBTextField;
import com.kuai.project.ai.services.llm.LLMService;
import com.kuai.project.ai.services.llm.LLMServiceFactory;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * Dialog for configuring LLM provider settings
 * Now persists generation parameters
 */
public class LLMConfigDialog extends JDialog {
    
    private static final String PREF_TEMPERATURE = "llm.parameter.temperature";
    private static final String PREF_MAX_TOKENS = "llm.parameter.maxtokens";
    private static final String PREF_STREAMING = "llm.parameter.streaming";
    
    private final Project project;
    private final LLMServiceFactory serviceFactory;
    private boolean okPressed = false;
    
    // UI Components
    private ComboBox<String> providerCombo;
    private ComboBox<String> modelCombo;
    private JBTextField apiKeyField;
    private JBTextField baseUrlField;
    private JButton testConnectionButton;
    private JLabel connectionStatusLabel;
    
    // Temperature and token controls
    private JSpinner temperatureSpinner;
    private JSpinner maxTokensSpinner;
    private JCheckBox streamingCheckbox;
    
    public LLMConfigDialog(Window owner, Project project) {
        super(owner, "AI Model Configuration", ModalityType.APPLICATION_MODAL);
        
        this.project = project;
        this.serviceFactory = new LLMServiceFactory(project);
        
        initComponents();
        loadCurrentSettings();
        loadGenerationParameters();  // Load saved generation parameters
        
        setSize(650, 550);
        setLocationRelativeTo(owner);
    }
    
    private void initComponents() {
        setLayout(new BorderLayout());
        
        // Main content panel
        JPanel contentPanel = new JPanel();
        contentPanel.setLayout(new BoxLayout(contentPanel, BoxLayout.Y_AXIS));
        contentPanel.setBorder(new EmptyBorder(15, 15, 15, 15));
        
        // Provider Section
        contentPanel.add(createSectionLabel("Provider Settings"));
        contentPanel.add(Box.createVerticalStrut(10));
        
        // Provider selector
        String[] providers = new String[LLMService.Provider.values().length];
        for (int i = 0; i < providers.length; i++) {
            providers[i] = LLMService.Provider.values()[i].getDisplayName();
        }
        
        providerCombo = new ComboBox<>(providers);
        providerCombo.setToolTipText("Select the AI service provider");
        providerCombo.addActionListener(e -> onProviderChanged());
        contentPanel.add(createFieldPanel("Provider:", providerCombo));
        contentPanel.add(Box.createVerticalStrut(5));
        
        // Model selector
        modelCombo = new ComboBox<>();
        modelCombo.setToolTipText("Select the AI model");
        contentPanel.add(createFieldPanel("Model:", modelCombo));
        contentPanel.add(Box.createVerticalStrut(5));
        
        // API Key field
        apiKeyField = new JBTextField();
        apiKeyField.setToolTipText("Enter your API key (required for cloud providers)");
        contentPanel.add(createFieldPanel("API Key:", apiKeyField));
        contentPanel.add(Box.createVerticalStrut(5));
        
        // Base URL field
        baseUrlField = new JBTextField();
        baseUrlField.setToolTipText("API endpoint URL (optional, uses default if empty)");
        contentPanel.add(createFieldPanel("Base URL:", baseUrlField));
        contentPanel.add(Box.createVerticalStrut(5));
        
        // Connection test
        JPanel testPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        testConnectionButton = new JButton("Test Connection");
        testConnectionButton.addActionListener(e -> testConnection());
        
        connectionStatusLabel = new JLabel("Not tested");
        connectionStatusLabel.setForeground(Color.GRAY);
        
        testPanel.add(testConnectionButton);
        testPanel.add(connectionStatusLabel);
        contentPanel.add(testPanel);
        
        contentPanel.add(Box.createVerticalStrut(20));
        
        // Generation Parameters Section
        contentPanel.add(createSectionLabel("Generation Parameters"));
        contentPanel.add(Box.createVerticalStrut(10));
        
        // Temperature control
        SpinnerNumberModel tempModel = new SpinnerNumberModel(0.7, 0.0, 2.0, 0.1);
        temperatureSpinner = new JSpinner(tempModel);
        ((JSpinner.DefaultEditor) temperatureSpinner.getEditor()).getTextField().setColumns(5);
        
        JPanel tempPanel = new JPanel(new BorderLayout(5, 0));
        tempPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        JBLabel tempLabel = new JBLabel("Temperature:");
        tempLabel.setPreferredSize(new Dimension(120, 25));
        tempLabel.setToolTipText("Controls randomness: 0=focused, 1=creative");
        tempPanel.add(tempLabel, BorderLayout.WEST);
        tempPanel.add(temperatureSpinner, BorderLayout.CENTER);
        contentPanel.add(tempPanel);
        contentPanel.add(Box.createVerticalStrut(5));
        
        // Max tokens control
        SpinnerNumberModel tokensModel = new SpinnerNumberModel(2000, 100, 32000, 100);
        maxTokensSpinner = new JSpinner(tokensModel);
        ((JSpinner.DefaultEditor) maxTokensSpinner.getEditor()).getTextField().setColumns(5);
        
        JPanel tokensPanel = new JPanel(new BorderLayout(5, 0));
        tokensPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        JBLabel tokensLabel = new JBLabel("Max Tokens:");
        tokensLabel.setPreferredSize(new Dimension(120, 25));
        tokensLabel.setToolTipText("Maximum response length");
        tokensPanel.add(tokensLabel, BorderLayout.WEST);
        tokensPanel.add(maxTokensSpinner, BorderLayout.CENTER);
        contentPanel.add(tokensPanel);
        contentPanel.add(Box.createVerticalStrut(5));
        
        // Streaming checkbox
        streamingCheckbox = new JCheckBox("Enable Streaming", true);
        streamingCheckbox.setToolTipText("Show response as it's generated");
        JPanel streamPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        streamPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        streamPanel.add(streamingCheckbox);
        contentPanel.add(streamPanel);
        
        // Help text
        contentPanel.add(Box.createVerticalStrut(15));
        JLabel helpLabel = new JLabel(
            "<html><i><small>Tip: For local models (Ollama), no API key is needed.<br>" +
            "For cloud providers, get your API key from their dashboard.</small></i></html>"
        );
        helpLabel.setForeground(Color.GRAY);
        contentPanel.add(helpLabel);
        
        // Buttons panel
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
        
        JButton okButton = new JButton("Save");
        okButton.addActionListener(e -> onOk());
        
        JButton cancelButton = new JButton("Cancel");
        cancelButton.addActionListener(e -> onCancel());
        
        buttonPanel.add(cancelButton);
        buttonPanel.add(okButton);
        
        // Add to dialog
        add(new JScrollPane(contentPanel), BorderLayout.CENTER);
        add(buttonPanel, BorderLayout.SOUTH);
        
        // Set default button
        getRootPane().setDefaultButton(okButton);
    }
    
    private JLabel createSectionLabel(String text) {
        JBLabel label = new JBLabel(text);
        label.setFont(label.getFont().deriveFont(Font.BOLD, 13f));
        return label;
    }
    
    private JPanel createFieldPanel(String labelText, JComponent field) {
        JPanel panel = new JPanel(new BorderLayout(5, 0));
        panel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        
        JBLabel label = new JBLabel(labelText);
        label.setPreferredSize(new Dimension(120, 25));
        panel.add(label, BorderLayout.WEST);
        panel.add(field, BorderLayout.CENTER);
        
        return panel;
    }
    
    private void loadCurrentSettings() {
        // Load current provider
        LLMService.Provider currentProvider = serviceFactory.getSelectedProvider();
        providerCombo.setSelectedItem(currentProvider.getDisplayName());
        
        // Update models for current provider
        updateModelList();
        
        // Load API key
        String apiKey = serviceFactory.getApiKey(currentProvider);
        if (apiKey != null) {
            apiKeyField.setText(apiKey);
        }
        
        // Load base URL
        String baseUrl = serviceFactory.getBaseUrl(currentProvider);
        if (baseUrl != null && !baseUrl.equals(currentProvider.getDefaultBaseUrl())) {
            baseUrlField.setText(baseUrl);
        }
        
        // Load selected model
        String selectedModel = serviceFactory.getSelectedModel(currentProvider);
        if (selectedModel != null) {
            modelCombo.setSelectedItem(selectedModel);
        }
        
        // Enable/disable API key field based on provider
        updateFieldStates();
    }
    
    /**
     * Load saved generation parameters from PropertiesComponent
     */
    private void loadGenerationParameters() {
        PropertiesComponent props = PropertiesComponent.getInstance(project);
        
        // Load temperature (store as string)
        String tempStr = props.getValue(PREF_TEMPERATURE, "0.7");
        try {
            double savedTemp = Double.parseDouble(tempStr);
            temperatureSpinner.setValue(savedTemp);
        } catch (NumberFormatException e) {
            temperatureSpinner.setValue(0.7); // Default on error
        }
        
        // Load max tokens (store as string)
        String tokensStr = props.getValue(PREF_MAX_TOKENS, "2000");
        try {
            int savedTokens = Integer.parseInt(tokensStr);
            maxTokensSpinner.setValue(savedTokens);
        } catch (NumberFormatException e) {
            maxTokensSpinner.setValue(2000); // Default on error
        }
        
        // Load streaming setting
        String streamingStr = props.getValue(PREF_STREAMING, "true");
        boolean savedStreaming = Boolean.parseBoolean(streamingStr);
        streamingCheckbox.setSelected(savedStreaming);
    }
    
    /**
     * Save generation parameters to PropertiesComponent
     */
    private void saveGenerationParameters() {
        PropertiesComponent props = PropertiesComponent.getInstance(project);
        
        // Save temperature
        double temperature = (Double) temperatureSpinner.getValue();
        props.setValue(PREF_TEMPERATURE, String.valueOf(temperature));
        
        // Save max tokens
        int maxTokens = (Integer) maxTokensSpinner.getValue();
        props.setValue(PREF_MAX_TOKENS, String.valueOf(maxTokens));
        
        // Save streaming setting
        boolean streaming = streamingCheckbox.isSelected();
        props.setValue(PREF_STREAMING, String.valueOf(streaming));
    }
    
    private void onProviderChanged() {
        updateModelList();
        updateFieldStates();
        
        // Load settings for new provider
        LLMService.Provider provider = getSelectedProvider();
        String apiKey = serviceFactory.getApiKey(provider);
        apiKeyField.setText(apiKey != null ? apiKey : "");
        
        String baseUrl = serviceFactory.getBaseUrl(provider);
        if (baseUrl != null && !baseUrl.equals(provider.getDefaultBaseUrl())) {
            baseUrlField.setText(baseUrl);
        } else {
            baseUrlField.setText("");
        }
        
        connectionStatusLabel.setText("Not tested");
        connectionStatusLabel.setForeground(Color.GRAY);
    }
    
    private void updateModelList() {
        modelCombo.removeAllItems();
        
        LLMService.Provider provider = getSelectedProvider();
        try {
            LLMService service = serviceFactory.getService(provider);
            String[] models = service.getAvailableModels();
            
            for (String model : models) {
                modelCombo.addItem(model);
            }
            
            // Select default model
            String defaultModel = service.getDefaultModel();
            modelCombo.setSelectedItem(defaultModel);
            
        } catch (Exception e) {
            modelCombo.addItem("Error loading models");
        }
    }
    
    private void updateFieldStates() {
        LLMService.Provider provider = getSelectedProvider();
        boolean requiresApiKey = !provider.equals(LLMService.Provider.OLLAMA);
        
        apiKeyField.setEnabled(requiresApiKey);
        
        if (!requiresApiKey) {
            apiKeyField.setText("");
            apiKeyField.setToolTipText("API key not required for local models");
        } else {
            apiKeyField.setToolTipText("Enter your API key from " + provider.getDisplayName());
        }
    }
    
    private LLMService.Provider getSelectedProvider() {
        String displayName = (String) providerCombo.getSelectedItem();
        for (LLMService.Provider provider : LLMService.Provider.values()) {
            if (provider.getDisplayName().equals(displayName)) {
                return provider;
            }
        }
        return LLMService.Provider.OLLAMA;
    }
    
    private void testConnection() {
        LLMService.Provider provider = getSelectedProvider();
        
        // Save current settings temporarily
        String apiKey = apiKeyField.getText().trim();
        String baseUrl = baseUrlField.getText().trim();
        
        if (provider.equals(LLMService.Provider.OLLAMA)) {
            // For Ollama, just test if empty
            apiKey = "";
        } else if (apiKey.isEmpty()) {
            connectionStatusLabel.setText("API key required");
            connectionStatusLabel.setForeground(Color.RED);
            return;
        }
        
        // Save to factory temporarily
        serviceFactory.setApiKey(provider, apiKey);
        if (!baseUrl.isEmpty()) {
            serviceFactory.setBaseUrl(provider, baseUrl);
        }
        
        connectionStatusLabel.setText("Testing...");
        connectionStatusLabel.setForeground(Color.BLUE);
        testConnectionButton.setEnabled(false);
        
        try {
            LLMService service = serviceFactory.getService(provider);
            service.checkConnection(
                isConnected -> {
                    SwingUtilities.invokeLater(() -> {
                        if (isConnected) {
                            connectionStatusLabel.setText("✓ Connected");
                            connectionStatusLabel.setForeground(new Color(0, 128, 0));
                        } else {
                            connectionStatusLabel.setText("✗ Connection failed");
                            connectionStatusLabel.setForeground(Color.RED);
                        }
                        testConnectionButton.setEnabled(true);
                    });
                },
                error -> {
                    SwingUtilities.invokeLater(() -> {
                        connectionStatusLabel.setText("✗ " + error);
                        connectionStatusLabel.setForeground(Color.RED);
                        testConnectionButton.setEnabled(true);
                    });
                }
            );
        } catch (Exception e) {
            connectionStatusLabel.setText("✗ Error: " + e.getMessage());
            connectionStatusLabel.setForeground(Color.RED);
            testConnectionButton.setEnabled(true);
        }
    }
    
    private void onOk() {
        // Validate inputs
        LLMService.Provider provider = getSelectedProvider();
        String apiKey = apiKeyField.getText().trim();
        
        if (!provider.equals(LLMService.Provider.OLLAMA) && apiKey.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                "API key is required for " + provider.getDisplayName(),
                "Validation Error", JOptionPane.WARNING_MESSAGE);
            return;
        }
        
        // Save provider settings
        serviceFactory.setSelectedProvider(provider);
        
        if (!provider.equals(LLMService.Provider.OLLAMA)) {
            serviceFactory.setApiKey(provider, apiKey);
        }
        
        String baseUrl = baseUrlField.getText().trim();
        if (!baseUrl.isEmpty()) {
            serviceFactory.setBaseUrl(provider, baseUrl);
        }
        
        String selectedModel = (String) modelCombo.getSelectedItem();
        if (selectedModel != null) {
            serviceFactory.setSelectedModel(provider, selectedModel);
        }
        
        // Save generation parameters
        saveGenerationParameters();
        
        okPressed = true;
        dispose();
    }
    
    private void onCancel() {
        okPressed = false;
        dispose();
    }
    
    public boolean isOkPressed() {
        return okPressed;
    }
    
    public double getTemperature() {
        return (Double) temperatureSpinner.getValue();
    }
    
    public int getMaxTokens() {
        return (Integer) maxTokensSpinner.getValue();
    }
    
    public boolean isStreamingEnabled() {
        return streamingCheckbox.isSelected();
    }
    
    public LLMService.Provider getSelectedProviderAfterSave() {
        return getSelectedProvider();
    }
    
    public String getSelectedModel() {
        return (String) modelCombo.getSelectedItem();
    }
}