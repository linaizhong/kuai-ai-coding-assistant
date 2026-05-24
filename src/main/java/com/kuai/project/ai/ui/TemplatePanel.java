package com.kuai.project.ai.ui;

import com.intellij.openapi.project.Project;
import com.intellij.ui.components.*;
import com.kuai.project.ai.services.TemplateManager;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.TitledBorder;
import java.awt.*;
import java.util.*;
import java.util.List;

/**
 * Panel for browsing and using prompt templates
 */
public class TemplatePanel extends JPanel {
    
    private final Project project;
    private final TemplateManager templateManager;
    private final JComboBox<String> categoryComboBox;
    private final JList<TemplateManager.PromptTemplate> templateList;
    private final DefaultListModel<TemplateManager.PromptTemplate> listModel;
    private final JTextArea previewArea;
    private final JPanel variablesPanel;
    private final Map<String, JTextField> variableFields;
    private TemplateSelectionListener selectionListener;
    
    public interface TemplateSelectionListener {
        void onTemplateSelected(String renderedPrompt);
    }
    
    public TemplatePanel(Project project) {
        this.project = project;
        this.templateManager = new TemplateManager(project);
        this.categoryComboBox = new JComboBox<>();
        this.listModel = new DefaultListModel<>();
        this.templateList = new JList<>(listModel);
        this.previewArea = new JTextArea();
        this.variablesPanel = new JPanel();
        this.variableFields = new HashMap<>();
        
        setLayout(new BorderLayout());
        initComponents();
        loadCategories();
        loadTemplates();
    }
    
    private void initComponents() {
        // Create split pane
        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
        splitPane.setResizeWeight(0.35);
        
        // Left panel: Template browser
        JPanel leftPanel = createBrowserPanel();
        
        // Right panel: Template editor
        JPanel rightPanel = createEditorPanel();
        
        splitPane.setLeftComponent(leftPanel);
        splitPane.setRightComponent(rightPanel);
        
        add(splitPane, BorderLayout.CENTER);
    }
    
    private JPanel createBrowserPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        
        // Header
        JPanel headerPanel = new JPanel(new BorderLayout(5, 5));
        headerPanel.setBorder(new EmptyBorder(10, 10, 10, 10));
        
        JLabel titleLabel = new JLabel("Templates");
        titleLabel.setFont(titleLabel.getFont().deriveFont(Font.BOLD, 14f));
        
        JButton newButton = new JButton("New");
        newButton.addActionListener(e -> createNewTemplate());
        
        JButton importButton = new JButton("Import");
        importButton.addActionListener(e -> importTemplate());
        
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 0));
        buttonPanel.add(importButton);
        buttonPanel.add(newButton);
        
        headerPanel.add(titleLabel, BorderLayout.WEST);
        headerPanel.add(buttonPanel, BorderLayout.EAST);
        
        // Category filter
        JPanel categoryPanel = new JPanel(new BorderLayout(5, 0));
        categoryPanel.setBorder(new EmptyBorder(0, 10, 10, 10));
        
        JLabel categoryLabel = new JLabel("Category:");
        categoryComboBox.addActionListener(e -> filterByCategory());
        
        categoryPanel.add(categoryLabel, BorderLayout.WEST);
        categoryPanel.add(categoryComboBox, BorderLayout.CENTER);
        
        // Template list
        templateList.setCellRenderer(new TemplateCellRenderer());
        templateList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        templateList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                onTemplateSelected();
            }
        });
        
        JBScrollPane scrollPane = new JBScrollPane(templateList);
        
        // Search
        JPanel searchPanel = new JPanel(new BorderLayout(5, 0));
        searchPanel.setBorder(new EmptyBorder(10, 10, 10, 10));
        
        JTextField searchField = new JTextField();
        searchField.putClientProperty("JTextField.placeholderText", "Search templates...");
        searchField.addActionListener(e -> searchTemplates(searchField.getText()));
        
        JButton searchButton = new JButton("🔍");
        searchButton.addActionListener(e -> searchTemplates(searchField.getText()));
        
        searchPanel.add(searchField, BorderLayout.CENTER);
        searchPanel.add(searchButton, BorderLayout.EAST);
        
        // Assemble
        JPanel topPanel = new JPanel(new BorderLayout());
        topPanel.add(headerPanel, BorderLayout.NORTH);
        topPanel.add(categoryPanel, BorderLayout.SOUTH);
        
        panel.add(topPanel, BorderLayout.NORTH);
        panel.add(scrollPane, BorderLayout.CENTER);
        panel.add(searchPanel, BorderLayout.SOUTH);
        
        return panel;
    }
    
    private JPanel createEditorPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        
        // Preview area
        JPanel previewPanel = new JPanel(new BorderLayout());
        previewPanel.setBorder(new TitledBorder("Template Preview"));
        
        previewArea.setEditable(false);
        previewArea.setLineWrap(true);
        previewArea.setWrapStyleWord(true);
        previewArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
        
        JBScrollPane previewScroll = new JBScrollPane(previewArea);
        previewPanel.add(previewScroll, BorderLayout.CENTER);
        
        // Variables panel
        variablesPanel.setLayout(new BoxLayout(variablesPanel, BoxLayout.Y_AXIS));
        variablesPanel.setBorder(new TitledBorder("Template Variables"));
        
        JBScrollPane variablesScroll = new JBScrollPane(variablesPanel);
        variablesScroll.setPreferredSize(new Dimension(300, 200));
        
        // Buttons panel
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
        
        JButton useButton = new JButton("Use Template");
        useButton.addActionListener(e -> useTemplate());
        
        JButton editButton = new JButton("Edit");
        editButton.addActionListener(e -> editTemplate());
        
        JButton duplicateButton = new JButton("Duplicate");
        duplicateButton.addActionListener(e -> duplicateTemplate());
        
        JButton exportButton = new JButton("Export");
        exportButton.addActionListener(e -> exportTemplate());
        
        JButton deleteButton = new JButton("Delete");
        deleteButton.addActionListener(e -> deleteTemplate());
        
        buttonPanel.add(exportButton);
        buttonPanel.add(duplicateButton);
        buttonPanel.add(editButton);
        buttonPanel.add(deleteButton);
        buttonPanel.add(useButton);
        
        // Assemble
        JSplitPane editorSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT);
        editorSplit.setResizeWeight(0.5);
        editorSplit.setTopComponent(previewPanel);
        editorSplit.setBottomComponent(variablesScroll);
        
        panel.add(editorSplit, BorderLayout.CENTER);
        panel.add(buttonPanel, BorderLayout.SOUTH);
        
        return panel;
    }
    
    private void loadCategories() {
        categoryComboBox.removeAllItems();
        categoryComboBox.addItem("All Categories");
        
        List<String> categories = templateManager.getCategories();
        for (String category : categories) {
            categoryComboBox.addItem(category);
        }
    }
    
    private void loadTemplates() {
        listModel.clear();
        List<TemplateManager.PromptTemplate> templates = templateManager.getAllTemplates();
        for (TemplateManager.PromptTemplate template : templates) {
            listModel.addElement(template);
        }
    }
    
    private void filterByCategory() {
        String selectedCategory = (String) categoryComboBox.getSelectedItem();
        listModel.clear();
        
        List<TemplateManager.PromptTemplate> templates;
        if ("All Categories".equals(selectedCategory)) {
            templates = templateManager.getAllTemplates();
        } else {
            templates = templateManager.getTemplatesByCategory(selectedCategory);
        }
        
        for (TemplateManager.PromptTemplate template : templates) {
            listModel.addElement(template);
        }
    }
    
    private void searchTemplates(String query) {
        if (query == null || query.trim().isEmpty()) {
            loadTemplates();
            return;
        }
        
        List<TemplateManager.PromptTemplate> results = 
            templateManager.searchTemplates(query.trim());
        
        listModel.clear();
        for (TemplateManager.PromptTemplate template : results) {
            listModel.addElement(template);
        }
    }
    
    private void onTemplateSelected() {
        TemplateManager.PromptTemplate template = templateList.getSelectedValue();
        if (template == null) {
            previewArea.setText("");
            variablesPanel.removeAll();
            variablesPanel.revalidate();
            variablesPanel.repaint();
            return;
        }
        
        // Show template preview
        previewArea.setText(template.getTemplate());
        previewArea.setCaretPosition(0);
        
        // Build variables panel
        buildVariablesPanel(template);
    }
    
    private void buildVariablesPanel(TemplateManager.PromptTemplate template) {
        variablesPanel.removeAll();
        variableFields.clear();
        
        List<String> variables = template.getVariables();
        if (variables.isEmpty()) {
            JLabel noVarsLabel = new JLabel("This template has no variables");
            noVarsLabel.setBorder(new EmptyBorder(10, 10, 10, 10));
            variablesPanel.add(noVarsLabel);
        } else {
            for (String variable : variables) {
                JPanel varPanel = new JPanel(new BorderLayout(5, 5));
                varPanel.setBorder(new EmptyBorder(5, 10, 5, 10));
                
                JLabel label = new JLabel(variable + ":");
                label.setPreferredSize(new Dimension(150, 25));
                
                JTextField field = new JTextField();
                field.setText(template.getDefaultValues().getOrDefault(variable, ""));
                variableFields.put(variable, field);
                
                varPanel.add(label, BorderLayout.WEST);
                varPanel.add(field, BorderLayout.CENTER);
                
                variablesPanel.add(varPanel);
            }
        }
        
        variablesPanel.revalidate();
        variablesPanel.repaint();
    }
    
    private void useTemplate() {
        TemplateManager.PromptTemplate template = templateList.getSelectedValue();
        if (template == null) {
            JOptionPane.showMessageDialog(this,
                "Please select a template first",
                "No Template Selected", JOptionPane.WARNING_MESSAGE);
            return;
        }
        
        // Collect variable values
        Map<String, String> values = new HashMap<>();
        for (Map.Entry<String, JTextField> entry : variableFields.entrySet()) {
            values.put(entry.getKey(), entry.getValue().getText());
        }
        
        // Render template
        String renderedPrompt = template.render(values);
        
        if (selectionListener != null) {
            selectionListener.onTemplateSelected(renderedPrompt);
        }
    }
    
    private void createNewTemplate() {
        TemplateEditorDialog dialog = new TemplateEditorDialog(
            SwingUtilities.getWindowAncestor(this),
            null,
            templateManager
        );
        dialog.setVisible(true);
        
        if (dialog.isOkPressed()) {
            loadCategories();
            loadTemplates();
        }
    }
    
    private void editTemplate() {
        TemplateManager.PromptTemplate template = templateList.getSelectedValue();
        if (template == null) return;
        
        if (template.isBuiltIn()) {
            JOptionPane.showMessageDialog(this,
                "Built-in templates cannot be edited.\nYou can duplicate this template to create an editable copy.",
                "Cannot Edit", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        
        TemplateEditorDialog dialog = new TemplateEditorDialog(
            SwingUtilities.getWindowAncestor(this),
            template,
            templateManager
        );
        dialog.setVisible(true);
        
        if (dialog.isOkPressed()) {
            loadCategories();
            loadTemplates();
        }
    }
    
    private void duplicateTemplate() {
        TemplateManager.PromptTemplate template = templateList.getSelectedValue();
        if (template == null) return;
        
        String newName = JOptionPane.showInputDialog(this,
            "Enter name for the new template:",
            template.getName() + " (Copy)");
        
        if (newName != null && !newName.trim().isEmpty()) {
            try {
                templateManager.duplicateTemplate(template.getId(), newName.trim());
                loadTemplates();
                JOptionPane.showMessageDialog(this,
                    "Template duplicated successfully!",
                    "Success", JOptionPane.INFORMATION_MESSAGE);
            } catch (Exception ex) {
                showError("Failed to duplicate template", ex);
            }
        }
    }
    
    private void exportTemplate() {
        TemplateManager.PromptTemplate template = templateList.getSelectedValue();
        if (template == null) return;
        
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle("Export Template");
        fileChooser.setSelectedFile(new java.io.File(
            template.getName().replaceAll("[^a-zA-Z0-9.-]", "_") + ".json"));
        
        if (fileChooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            try {
                templateManager.exportTemplate(
                    template.getId(),
                    fileChooser.getSelectedFile().getAbsolutePath()
                );
                JOptionPane.showMessageDialog(this,
                    "Template exported successfully!",
                    "Success", JOptionPane.INFORMATION_MESSAGE);
            } catch (Exception ex) {
                showError("Failed to export template", ex);
            }
        }
    }
    
    private void importTemplate() {
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle("Import Template");
        
        if (fileChooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            try {
                templateManager.importTemplate(
                    fileChooser.getSelectedFile().getAbsolutePath()
                );
                loadCategories();
                loadTemplates();
                JOptionPane.showMessageDialog(this,
                    "Template imported successfully!",
                    "Success", JOptionPane.INFORMATION_MESSAGE);
            } catch (Exception ex) {
                showError("Failed to import template", ex);
            }
        }
    }
    
    private void deleteTemplate() {
        TemplateManager.PromptTemplate template = templateList.getSelectedValue();
        if (template == null) return;
        
        if (template.isBuiltIn()) {
            JOptionPane.showMessageDialog(this,
                "Built-in templates cannot be deleted.",
                "Cannot Delete", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        
        int result = JOptionPane.showConfirmDialog(this,
            "Are you sure you want to delete this template?",
            "Confirm Delete",
            JOptionPane.YES_NO_OPTION,
            JOptionPane.WARNING_MESSAGE);
        
        if (result == JOptionPane.YES_OPTION) {
            try {
                templateManager.deleteTemplate(template.getId());
                loadTemplates();
            } catch (Exception ex) {
                showError("Failed to delete template", ex);
            }
        }
    }
    
    public void setSelectionListener(TemplateSelectionListener listener) {
        this.selectionListener = listener;
    }
    
    private void showError(String message, Exception ex) {
        JOptionPane.showMessageDialog(this,
            message + "\n" + ex.getMessage(),
            "Error", JOptionPane.ERROR_MESSAGE);
    }
    
    /**
     * Custom cell renderer for template list
     */
    private static class TemplateCellRenderer extends JPanel implements ListCellRenderer<TemplateManager.PromptTemplate> {
        private final JLabel nameLabel;
        private final JLabel descLabel;
        private final JLabel categoryLabel;
        
        public TemplateCellRenderer() {
            setLayout(new BorderLayout(5, 3));
            setBorder(new EmptyBorder(8, 10, 8, 10));
            
            nameLabel = new JLabel();
            nameLabel.setFont(nameLabel.getFont().deriveFont(Font.BOLD));
            
            descLabel = new JLabel();
            descLabel.setFont(descLabel.getFont().deriveFont(10f));
            descLabel.setForeground(Color.GRAY);
            
            categoryLabel = new JLabel();
            categoryLabel.setFont(categoryLabel.getFont().deriveFont(10f));
            categoryLabel.setForeground(new Color(70, 130, 180));
            
            JPanel bottomPanel = new JPanel(new BorderLayout());
            bottomPanel.setOpaque(false);
            bottomPanel.add(descLabel, BorderLayout.CENTER);
            bottomPanel.add(categoryLabel, BorderLayout.EAST);
            
            add(nameLabel, BorderLayout.NORTH);
            add(bottomPanel, BorderLayout.SOUTH);
        }
        
        @Override
        public Component getListCellRendererComponent(
                JList<? extends TemplateManager.PromptTemplate> list,
                TemplateManager.PromptTemplate template,
                int index,
                boolean isSelected,
                boolean cellHasFocus) {
            
            String name = template.getName();
            if (template.isBuiltIn()) {
                name += " 📌";
            }
            nameLabel.setText(name);
            descLabel.setText(template.getDescription());
            categoryLabel.setText(template.getCategory());
            
            if (isSelected) {
                setBackground(list.getSelectionBackground());
                nameLabel.setForeground(list.getSelectionForeground());
            } else {
                setBackground(list.getBackground());
                nameLabel.setForeground(list.getForeground());
            }
            
            setOpaque(true);
            return this;
        }
    }
}