package com.kuai.project.ai.ui;

import com.kuai.project.ai.services.TemplateManager;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * Dialog for creating and editing prompt templates
 */
public class TemplateEditorDialog extends JDialog {
    
    private final TemplateManager templateManager;
    private final TemplateManager.PromptTemplate template;
    private boolean okPressed = false;
    
    private JTextField nameField;
    private JTextField categoryField;
    private JTextArea descriptionArea;
    private JTextArea templateArea;
    private JCheckBox builtInCheckbox;
    
    public TemplateEditorDialog(Window owner, TemplateManager.PromptTemplate template, 
                                TemplateManager templateManager) {
        super(owner, template == null ? "New Template" : "Edit Template", 
              ModalityType.APPLICATION_MODAL);
        
        this.templateManager = templateManager;
        this.template = template != null ? template : new TemplateManager.PromptTemplate();
        
        initComponents();
        loadTemplate();
        
        setSize(700, 600);
        setLocationRelativeTo(owner);
    }
    
    private void initComponents() {
        setLayout(new BorderLayout());
        
        // Main content panel
        JPanel contentPanel = new JPanel();
        contentPanel.setLayout(new BoxLayout(contentPanel, BoxLayout.Y_AXIS));
        contentPanel.setBorder(new EmptyBorder(15, 15, 15, 15));
        
        // Name field
        JPanel namePanel = createFieldPanel("Template Name:", 
            nameField = new JTextField());
        
        // Category field
        JPanel categoryPanel = createFieldPanel("Category:", 
            categoryField = new JTextField());
        
        // Description
        JPanel descPanel = new JPanel(new BorderLayout(5, 5));
        descPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 100));
        JLabel descLabel = new JLabel("Description:");
        descriptionArea = new JTextArea(3, 40);
        descriptionArea.setLineWrap(true);
        descriptionArea.setWrapStyleWord(true);
        JScrollPane descScroll = new JScrollPane(descriptionArea);
        descPanel.add(descLabel, BorderLayout.NORTH);
        descPanel.add(descScroll, BorderLayout.CENTER);
        
        // Template content
        JPanel templatePanel = new JPanel(new BorderLayout(5, 5));
        JLabel templateLabel = new JLabel("Template Content (use {{variable_name}} for variables):");
        templateArea = new JTextArea(15, 40);
        templateArea.setLineWrap(true);
        templateArea.setWrapStyleWord(true);
        templateArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
        JScrollPane templateScroll = new JScrollPane(templateArea);
        templatePanel.add(templateLabel, BorderLayout.NORTH);
        templatePanel.add(templateScroll, BorderLayout.CENTER);
        
        // Help text
        JLabel helpLabel = new JLabel(
            "<html><i>Tip: Use {{variable_name}} syntax to create template variables.<br>" +
            "Example: Create a {{language}} class named {{class_name}} that {{functionality}}.</i></html>"
        );
        helpLabel.setForeground(Color.GRAY);
        helpLabel.setBorder(new EmptyBorder(5, 0, 10, 0));
        
        // Add all panels
        contentPanel.add(namePanel);
        contentPanel.add(Box.createVerticalStrut(10));
        contentPanel.add(categoryPanel);
        contentPanel.add(Box.createVerticalStrut(10));
        contentPanel.add(descPanel);
        contentPanel.add(Box.createVerticalStrut(10));
        contentPanel.add(helpLabel);
        contentPanel.add(templatePanel);
        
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
    
    private JPanel createFieldPanel(String label, JTextField field) {
        JPanel panel = new JPanel(new BorderLayout(5, 5));
        panel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        
        JLabel jLabel = new JLabel(label);
        jLabel.setPreferredSize(new Dimension(120, 25));
        
        panel.add(jLabel, BorderLayout.WEST);
        panel.add(field, BorderLayout.CENTER);
        
        return panel;
    }
    
    private void loadTemplate() {
        if (template.getId() != null) {
            nameField.setText(template.getName());
            categoryField.setText(template.getCategory());
            descriptionArea.setText(template.getDescription());
            templateArea.setText(template.getTemplate());
        } else {
            // Set some defaults for new templates
            categoryField.setText("Custom");
        }
    }
    
    private void onOk() {
        // Validate inputs
        if (nameField.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(this,
                "Please enter a template name",
                "Validation Error", JOptionPane.WARNING_MESSAGE);
            return;
        }
        
        if (categoryField.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(this,
                "Please enter a category",
                "Validation Error", JOptionPane.WARNING_MESSAGE);
            return;
        }
        
        if (templateArea.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(this,
                "Please enter template content",
                "Validation Error", JOptionPane.WARNING_MESSAGE);
            return;
        }
        
        // Update template
        template.setName(nameField.getText().trim());
        template.setCategory(categoryField.getText().trim());
        template.setDescription(descriptionArea.getText().trim());
        template.setTemplate(templateArea.getText().trim());
        
        // Save template
        try {
            templateManager.saveTemplate(template);
            okPressed = true;
            dispose();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this,
                "Failed to save template:\n" + ex.getMessage(),
                "Error", JOptionPane.ERROR_MESSAGE);
        }
    }
    
    private void onCancel() {
        okPressed = false;
        dispose();
    }
    
    public boolean isOkPressed() {
        return okPressed;
    }
}