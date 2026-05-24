package com.kuai.project.ai.ui;

import com.intellij.openapi.fileChooser.FileChooser;
import com.intellij.openapi.fileChooser.FileChooserDescriptor;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.ComboBox;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.ui.components.JBLabel;
import com.intellij.ui.components.JBScrollPane;
import com.intellij.ui.components.JBTextField;
import com.kuai.project.ai.models.ProjectConfig;
import com.kuai.project.ai.services.llm.LLMService;
import com.kuai.project.ai.services.llm.LLMServiceFactory;

import javax.swing.*;
import java.awt.*;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.prefs.Preferences;

/**
 * Enhanced panel for configuring project settings with multi-provider LLM support
 * and advanced project type categorization
 */
public class ProjectConfigPanel extends JPanel {

    /**
     * Listener interface for config field changes.
     * Fired on focus-lost for text fields; immediately for combos and checkboxes.
     */
    public interface ConfigChangeListener {
        void onConfigChanged(ProjectConfig config);
    }

    private final List<ConfigChangeListener> changeListeners = new ArrayList<>();
    /** Guards against re-entrant / feedback-loop events during programmatic population. */
    private boolean suppressChangeEvents = false;

    public void addChangeListener(ConfigChangeListener listener) {
        changeListeners.add(listener);
    }

    public void removeChangeListener(ConfigChangeListener listener) {
        changeListeners.remove(listener);
    }

    /** Fire all registered listeners with the current config snapshot. */
    private void fireConfigChanged() {
        if (suppressChangeEvents || changeListeners.isEmpty()) return;
        ProjectConfig snapshot = getProjectConfig();
        for (ConfigChangeListener l : changeListeners) {
            l.onConfigChanged(snapshot);
        }
    }
    private final Project project;
    private JBTextField projectNameField;
    private JBTextField groupIdField;
    private JBTextField artifactIdField;
    private JBTextField versionField;
    private JBTextField descriptionField;
    private JBTextField projectFolderField;
    private JButton browseFolderButton;
    
    // Enhanced project type selection - CHANGED: JComboBox → ComboBox
    private ComboBox<String> projectCategoryCombo;
    private ComboBox<String> projectTypeCombo;
    private ComboBox<String> frameworkCombo;
    private ComboBox<String> frontendCombo;
    private ComboBox<String> apiStyleCombo;
    private ComboBox<String> securityCombo;
    private ComboBox<String> databaseCombo;
    
    // Feature flags
    private JCheckBox includeDockerCheckbox;
    private JCheckBox includeKubernetesCheckbox;
    private JCheckBox includeSwaggerCheckbox;
    private JCheckBox includeMetricsCheckbox;
    private JCheckBox includeTestsCheckbox;
    
    // Advanced panel reference
    private JPanel advancedPanel;  // NEW: Store reference for show/hide
    
    private ComboBox<String> javaVersionCombo;
    private ComboBox<String> buildToolCombo;
    private ComboBox<String> packagingCombo;
    
    
    private LLMServiceFactory serviceFactory;
    
    // Project template data (using arrays instead of ProjectTemplate class)
    private String[] templateIds;
    private String[] templateNames;
    private String[] templateDescriptions;
    private String[][] templateTags;
    private String[] templateCategories;
    
    // Preferences for remembering last folder
    private static final String PREF_LAST_FOLDER = "lastProjectFolder";
    private static final String PREF_LAST_CATEGORY = "lastProjectCategory";
    private final Preferences preferences;

    public ProjectConfigPanel(Project project) {
        this.project = project;
        this.serviceFactory = new LLMServiceFactory(project);
        this.preferences = Preferences.userNodeForPackage(getClass());
        loadProjectTemplates();
        setLayout(new BorderLayout());
        initComponents();
        loadLastFolder();
        loadLastCategory();
    }

    private void loadProjectTemplates() {
        // Load project templates as arrays (since we don't have ProjectTemplate class)
        templateIds = new String[] {
            "console-plain", "console-picocli", "swing-app", "javafx-app", "swt-app",
            "spring-rest", "spring-web", "spring-react-jwt", "spring-graphql-react",
            "spring-react-oauth2", "spring-vue-jwt", "quarkus-rest", "micronaut-rest",
            "microservice-spring", "batch-spring", "library-maven", "android-app"
        };
        
        templateNames = new String[] {
            "Java Console Application",
            "Console Application (Picocli)",
            "Swing Application", 
            "JavaFX Application",
            "SWT Application",
            "Spring Boot REST API",
            "Spring Boot Web Application", 
            "Spring Boot + React + JWT",
            "Spring Boot + GraphQL + React",
            "Spring Boot + React + OAuth2",
            "Spring Boot + Vue.js + JWT",
            "Quarkus REST API",
            "Micronaut REST API",
            "Spring Cloud Microservice",
            "Spring Batch Application",
            "Java Library (Maven)",
            "Android Application"
        };
        
        templateDescriptions = new String[] {
            "Plain command-line application with main method",
            "Professional CLI with Picocli framework",
            "Legacy desktop UI application", 
            "Modern desktop UI application",
            "Eclipse Standard Widget Toolkit application",
            "RESTful web service with Spring Boot",
            "Traditional web application with Spring MVC", 
            "Full-stack application with React frontend and JWT security",
            "Full-stack application with GraphQL and React frontend",
            "Full-stack application with React frontend and OAuth2 security",
            "Full-stack application with Vue.js frontend and JWT security",
            "Lightning-fast REST API with Quarkus",
            "Microservice-ready REST API with Micronaut",
            "Microservice with service discovery and configuration",
            "Batch processing application",
            "Library project for Maven Central",
            "Android mobile application"
        };
        
        templateCategories = new String[] {
            "desktop", "desktop", "desktop", "desktop", "desktop",
            "web-backend", "web-backend", "fullstack", "fullstack", "fullstack",
            "fullstack", "web-backend", "web-backend", "microservices", "data-batch",
            "library", "mobile"
        };
        
        templateTags = new String[][] {
            {"cli", "console", "basic"},
            {"cli", "console", "picocli"},
            {"gui", "desktop", "swing"},
            {"gui", "desktop", "javafx"},
            {"gui", "desktop", "swt", "eclipse"},
            {"spring", "rest", "web", "backend"},
            {"spring", "web", "mvc", "backend"},
            {"spring", "react", "jwt", "fullstack", "security"},
            {"spring", "graphql", "react", "fullstack"},
            {"spring", "react", "oauth2", "fullstack", "security"},
            {"spring", "vue", "jwt", "fullstack"},
            {"quarkus", "rest", "web", "backend"},
            {"micronaut", "rest", "microservice", "backend"},
            {"spring", "cloud", "microservice", "distributed"},
            {"spring", "batch", "data", "processing"},
            {"library", "maven", "jar"},
            {"android", "mobile", "kotlin", "java"}
        };
    }

    private void initComponents() {
        // MODIFIED: Create main panel with 400px max width
        JPanel mainPanel = new JPanel() {
            @Override
            public Dimension getPreferredSize() {
                Dimension size = super.getPreferredSize();
                size.width = Math.min(400, size.width);
                return size;
            }
            
            @Override
            public Dimension getMaximumSize() {
                Dimension size = super.getMaximumSize();
                size.width = 400;
                return size;
            }
        };
        mainPanel.setLayout(new BoxLayout(mainPanel, BoxLayout.Y_AXIS));
        mainPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        // Project Folder Section
        mainPanel.add(createSectionLabel("Project Location"));
        
        JPanel folderPanel = new JPanel(new BorderLayout(5, 0));
        // MODIFIED: Limit folder panel to 400px
        folderPanel.setMaximumSize(new Dimension(400, 30));
        folderPanel.setPreferredSize(new Dimension(400, 30));
        
        JBLabel folderLabel = new JBLabel("Folder:");
        folderLabel.setPreferredSize(new Dimension(100, 25));
        folderPanel.add(folderLabel, BorderLayout.WEST);
        
        projectFolderField = new JBTextField();
        projectFolderField.setToolTipText("Select a folder where the project will be created");
        projectFolderField.addFocusListener(new FocusAdapter() {
            @Override public void focusLost(FocusEvent e) { fireConfigChanged(); }
        });
        folderPanel.add(projectFolderField, BorderLayout.CENTER);
        
        browseFolderButton = new JButton("Browse...");
        browseFolderButton.addActionListener(e -> browseForFolder());
        folderPanel.add(browseFolderButton, BorderLayout.EAST);
        
        mainPanel.add(folderPanel);
        mainPanel.add(Box.createVerticalStrut(15));

        mainPanel.add(Box.createVerticalStrut(5));

        // ===== Project Type Selection Section =====
        mainPanel.add(createSectionLabel("Project Type Selection"));
        
        // Project Category - CHANGED: JComboBox → ComboBox
        projectCategoryCombo = new ComboBox<>(new String[]{
            "Desktop Applications",
            "Web & Backend",
            "Full-Stack Applications", 
            "Microservices & Cloud",
            "Data & Batch Processing",
            "Mobile Applications",
            "Libraries & Tools"
        });
        projectCategoryCombo.setToolTipText("Select a project category to filter available types");
        projectCategoryCombo.addActionListener(e -> onCategoryChanged());
        projectCategoryCombo.addActionListener(e -> fireConfigChanged());
        mainPanel.add(createFieldPanel("Category:", projectCategoryCombo));
        
        // Project Type (dynamically populated based on category) - CHANGED: JComboBox → ComboBox
        projectTypeCombo = new ComboBox<>();
        projectTypeCombo.setToolTipText("Select the specific project template");
        projectTypeCombo.addActionListener(e -> onProjectTypeChanged());
        projectTypeCombo.addActionListener(e -> fireConfigChanged());
        mainPanel.add(createFieldPanel("Project Type:", projectTypeCombo));
        
        // Advanced Configuration Panel (collapsible) - Store reference
        advancedPanel = createCollapsiblePanel("Advanced Configuration", createAdvancedConfigPanel());
        mainPanel.add(advancedPanel);
        mainPanel.add(Box.createVerticalStrut(10));

        // ===== Project Metadata Section =====
        mainPanel.add(createSectionLabel("Project Metadata"));
        
        groupIdField = new JBTextField("com.example");
        groupIdField.addFocusListener(new FocusAdapter() {
            @Override public void focusLost(FocusEvent e) { fireConfigChanged(); }
        });
        mainPanel.add(createFieldPanel("Group:", groupIdField));
        
        artifactIdField = new JBTextField("demo");
        artifactIdField.addFocusListener(new FocusAdapter() {
            @Override public void focusLost(FocusEvent e) { fireConfigChanged(); }
        });
        mainPanel.add(createFieldPanel("Artifact:", artifactIdField));
        
        projectNameField = new JBTextField("Demo Project");
        projectNameField.addFocusListener(new FocusAdapter() {
            @Override public void focusLost(FocusEvent e) { fireConfigChanged(); }
        });
        mainPanel.add(createFieldPanel("Name:", projectNameField));
        
        descriptionField = new JBTextField("Demo project");
        descriptionField.addFocusListener(new FocusAdapter() {
            @Override public void focusLost(FocusEvent e) { fireConfigChanged(); }
        });
        mainPanel.add(createFieldPanel("Description:", descriptionField));
        
        versionField = new JBTextField("1.0.0");
        versionField.addFocusListener(new FocusAdapter() {
            @Override public void focusLost(FocusEvent e) { fireConfigChanged(); }
        });
        mainPanel.add(createFieldPanel("Version:", versionField));
        
        // CHANGED: JComboBox → ComboBox
        packagingCombo = new ComboBox<>(new String[]{"jar", "war"});
        packagingCombo.addActionListener(e -> fireConfigChanged());
        mainPanel.add(createFieldPanel("Packaging:", packagingCombo));
        
        mainPanel.add(Box.createVerticalStrut(10));

        // ===== Build Configuration Section =====
        mainPanel.add(createSectionLabel("Build Configuration"));
        
        // CHANGED: JComboBox → ComboBox
        javaVersionCombo = new ComboBox<>(new String[]{
            "21", "17", "11", "8"
        });
        javaVersionCombo.addActionListener(e -> fireConfigChanged());
        mainPanel.add(createFieldPanel("Java Version:", javaVersionCombo));
        
        // CHANGED: JComboBox → ComboBox
        buildToolCombo = new ComboBox<>(new String[]{
            "Gradle - Groovy", "Gradle - Kotlin", "Maven"
        });
        buildToolCombo.addActionListener(e -> fireConfigChanged());
        mainPanel.add(createFieldPanel("Build Tool:", buildToolCombo));
        
        mainPanel.add(Box.createVerticalStrut(20));

        // Add scroll pane
        JBScrollPane scrollPane = new JBScrollPane(mainPanel);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);
        
        add(scrollPane, BorderLayout.CENTER);
        
        // Initialize UI based on selected category
        onCategoryChanged();
    }

    /**
     * Create advanced configuration panel
     */
    private JPanel createAdvancedConfigPanel() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        
        // Framework selection - CHANGED: JComboBox → ComboBox
        frameworkCombo = new ComboBox<>(new String[]{
            "Spring Boot", "Quarkus", "Micronaut", "Dropwizard", "Vanilla Java"
        });
        frameworkCombo.setToolTipText("Select the application framework");
        frameworkCombo.addActionListener(e -> fireConfigChanged());
        panel.add(createFieldPanel("Framework:", frameworkCombo));
        
        // Frontend selection - CHANGED: JComboBox → ComboBox
        frontendCombo = new ComboBox<>(new String[]{
            "None (Backend only)", "React", "Vue.js", "Angular", "Thymeleaf (Server-side)"
        });
        frontendCombo.setToolTipText("Select frontend technology");
        frontendCombo.addActionListener(e -> fireConfigChanged());
        panel.add(createFieldPanel("Frontend:", frontendCombo));
        
        // API Style selection - CHANGED: JComboBox → ComboBox
        apiStyleCombo = new ComboBox<>(new String[]{
            "REST", "GraphQL", "gRPC", "WebSocket", "Mixed"
        });
        apiStyleCombo.setToolTipText("Select API style");
        apiStyleCombo.addActionListener(e -> fireConfigChanged());
        panel.add(createFieldPanel("API Style:", apiStyleCombo));
        
        // Security selection - CHANGED: JComboBox → ComboBox
        securityCombo = new ComboBox<>(new String[]{
            "None", "JWT", "OAuth2", "Basic Auth", "LDAP"
        });
        securityCombo.setToolTipText("Select security mechanism");
        securityCombo.addActionListener(e -> fireConfigChanged());
        panel.add(createFieldPanel("Security:", securityCombo));
        
        // Database selection - CHANGED: JComboBox → ComboBox
        databaseCombo = new ComboBox<>(new String[]{
            "None", "PostgreSQL", "MySQL", "MongoDB", "H2 (In-memory)", "Redis"
        });
        databaseCombo.setToolTipText("Select database technology");
        databaseCombo.addActionListener(e -> fireConfigChanged());
        panel.add(createFieldPanel("Database:", databaseCombo));
        
        // Feature flags section
        panel.add(Box.createVerticalStrut(10));
        panel.add(createSectionLabel("Features"));
        
        includeDockerCheckbox = new JCheckBox("Docker Support");
        includeDockerCheckbox.setToolTipText("Include Dockerfile and docker-compose.yml");
        includeDockerCheckbox.addActionListener(e -> fireConfigChanged());
        panel.add(createCheckboxPanel(includeDockerCheckbox));
        
        includeKubernetesCheckbox = new JCheckBox("Kubernetes Manifests");
        includeKubernetesCheckbox.setToolTipText("Include Kubernetes deployment files");
        includeKubernetesCheckbox.addActionListener(e -> fireConfigChanged());
        panel.add(createCheckboxPanel(includeKubernetesCheckbox));
        
        includeSwaggerCheckbox = new JCheckBox("OpenAPI/Swagger Documentation");
        includeSwaggerCheckbox.setToolTipText("Include Swagger/OpenAPI configuration");
        includeSwaggerCheckbox.addActionListener(e -> fireConfigChanged());
        panel.add(createCheckboxPanel(includeSwaggerCheckbox));
        
        includeMetricsCheckbox = new JCheckBox("Metrics & Monitoring");
        includeMetricsCheckbox.setToolTipText("Include metrics and monitoring configuration");
        includeMetricsCheckbox.addActionListener(e -> fireConfigChanged());
        panel.add(createCheckboxPanel(includeMetricsCheckbox));
        
        includeTestsCheckbox = new JCheckBox("Include Unit Tests", true);
        includeTestsCheckbox.setToolTipText("Generate unit test files");
        includeTestsCheckbox.addActionListener(e -> fireConfigChanged());
        panel.add(createCheckboxPanel(includeTestsCheckbox));
        
        return panel;
    }

    /**
     * Create a collapsible panel
     */
    private JPanel createCollapsiblePanel(String title, JComponent content) {
        JPanel panel = new JPanel(new BorderLayout());
        JButton toggleButton = new JButton("▼ " + title);
        toggleButton.setHorizontalAlignment(SwingConstants.LEFT);
        toggleButton.setBorder(BorderFactory.createEmptyBorder(2, 0, 2, 0));
        toggleButton.setContentAreaFilled(false);
        
        final boolean[] isExpanded = {true};
        
        toggleButton.addActionListener(e -> {
            isExpanded[0] = !isExpanded[0];
            content.setVisible(isExpanded[0]);
            toggleButton.setText((isExpanded[0] ? "▼ " : "► ") + title);
            panel.revalidate();
            panel.repaint();
        });
        
        panel.add(toggleButton, BorderLayout.NORTH);
        panel.add(content, BorderLayout.CENTER);
        
        return panel;
    }

    /**
     * Called when category selection changes
     */
    private void onCategoryChanged() {
        if (projectTypeCombo == null) return;
        
        String selectedCategory = (String) projectCategoryCombo.getSelectedItem();
        if (selectedCategory == null) return;
        
        // Map UI categories to template categories
        String templateCategory = mapToTemplateCategory(selectedCategory);
        
        // Filter project types by category
        DefaultComboBoxModel<String> model = new DefaultComboBoxModel<>();
        for (int i = 0; i < templateIds.length; i++) {
            if (templateCategories[i].equals(templateCategory)) {
                model.addElement(templateNames[i]);
            }
        }
        
        projectTypeCombo.setModel(model);
        
        if (model.getSize() > 0) {
            projectTypeCombo.setSelectedIndex(0);
            onProjectTypeChanged();
        }
        
        // Save last selected category
        preferences.put(PREF_LAST_CATEGORY, selectedCategory);
    }

    /**
     * Called when project type selection changes
     */
    private void onProjectTypeChanged() {
        String selectedTypeName = (String) projectTypeCombo.getSelectedItem();
        if (selectedTypeName == null) return;
        
        // Find the corresponding template index
        int templateIndex = -1;
        for (int i = 0; i < templateNames.length; i++) {
            if (templateNames[i].equals(selectedTypeName)) {
                templateIndex = i;
                break;
            }
        }
        
        if (templateIndex == -1) return;
        
        // Update description field with template description
        descriptionField.setText(templateDescriptions[templateIndex]);
        
        // Determine if advanced configuration should be shown
        boolean showAdvanced = shouldShowAdvancedConfig(selectedTypeName, templateTags[templateIndex]);
        advancedPanel.setVisible(showAdvanced);
        
        // ALWAYS update advanced fields based on template tags
        // This ensures framework is set correctly even when advanced panel is hidden
        updateAdvancedFieldsFromTags(templateTags[templateIndex]);
    }
    
    /**
     * Determine if advanced configuration should be shown based on project type
     */
    private boolean shouldShowAdvancedConfig(String typeName, String[] tags) {
        // Desktop applications don't need web/database/API config
        if (typeName.contains("Console") || 
            typeName.contains("Swing") || 
            typeName.contains("JavaFX") ||
            typeName.contains("SWT") ||
            typeName.toLowerCase().contains("desktop") ||
            typeName.toLowerCase().contains("cli")) {
            return false;
        }
        
        // Library projects don't need advanced config
        if (typeName.toLowerCase().contains("library") ||
            typeName.toLowerCase().contains("jar")) {
            return false;
        }
        
        // Check tags for desktop indicators
        for (String tag : tags) {
            String lowerTag = tag.toLowerCase();
            if (lowerTag.equals("cli") || 
                lowerTag.equals("console") ||
                lowerTag.equals("gui") ||
                lowerTag.equals("desktop") ||
                lowerTag.equals("swing") ||
                lowerTag.equals("javafx") ||
                lowerTag.equals("swt")) {
                return false;
            }
        }
        
        // Show advanced config for web, backend, microservices, etc.
        return true;
    }

    /**
     * Update advanced fields based on template tags
     */
    private void updateAdvancedFieldsFromTags(String[] tags) {
        // Check if this is a desktop/CLI application FIRST
        boolean isDesktopApp = false;
        for (String tag : tags) {
            String lowerTag = tag.toLowerCase();
            if (lowerTag.equals("cli") || lowerTag.equals("console") || 
                lowerTag.equals("gui") || lowerTag.equals("desktop") ||
                lowerTag.equals("swing") || lowerTag.equals("javafx") || 
                lowerTag.equals("swt")) {
                isDesktopApp = true;
                break;
            }
        }
        
        // Set framework default based on application type
        if (isDesktopApp) {
            frameworkCombo.setSelectedItem("Vanilla Java");  // Desktop apps default to Vanilla Java
        } else {
            frameworkCombo.setSelectedItem("Spring Boot");   // Web/backend apps default to Spring Boot
        }
        
        // Reset other fields to defaults
        frontendCombo.setSelectedItem("None (Backend only)");
        apiStyleCombo.setSelectedItem("REST");
        securityCombo.setSelectedItem("None");
        databaseCombo.setSelectedItem("None");
        
        // Reset feature flags
        includeDockerCheckbox.setSelected(false);
        includeKubernetesCheckbox.setSelected(false);
        includeSwaggerCheckbox.setSelected(false);
        includeMetricsCheckbox.setSelected(false);
        includeTestsCheckbox.setSelected(true);
        
        // Update based on tags
        for (String tag : tags) {
            switch (tag.toLowerCase()) {
                case "spring":
                    frameworkCombo.setSelectedItem("Spring Boot");
                    break;
                case "quarkus":
                    frameworkCombo.setSelectedItem("Quarkus");
                    break;
                case "micronaut":
                    frameworkCombo.setSelectedItem("Micronaut");
                    break;
                case "react":
                    frontendCombo.setSelectedItem("React");
                    break;
                case "vue":
                    frontendCombo.setSelectedItem("Vue.js");
                    break;
                case "angular":
                    frontendCombo.setSelectedItem("Angular");
                    break;
                case "graphql":
                    apiStyleCombo.setSelectedItem("GraphQL");
                    break;
                case "grpc":
                    apiStyleCombo.setSelectedItem("gRPC");
                    break;
                case "jwt":
                    securityCombo.setSelectedItem("JWT");
                    break;
                case "oauth2":
                    securityCombo.setSelectedItem("OAuth2");
                    break;
                case "postgres":
                case "mysql":
                case "mongodb":
                    databaseCombo.setSelectedItem(capitalize(tag));
                    break;
                case "microservice":
                case "distributed":
                case "cloud":
                    includeDockerCheckbox.setSelected(true);
                    includeKubernetesCheckbox.setSelected(true);
                    break;
            }
        }
    }

    /**
     * Map UI category to template category
     */
    private String mapToTemplateCategory(String uiCategory) {
        switch (uiCategory) {
            case "Desktop Applications":
                return "desktop";
            case "Web & Backend":
                return "web-backend";
            case "Full-Stack Applications":
                return "fullstack";
            case "Microservices & Cloud":
                return "microservices";
            case "Data & Batch Processing":
                return "data-batch";
            case "Mobile Applications":
                return "mobile";
            case "Libraries & Tools":
                return "library";
            default:
                return "desktop";
        }
    }






    /**
     * Load last selected category from preferences
     */
    private void loadLastCategory() {
        String lastCategory = preferences.get(PREF_LAST_CATEGORY, "Desktop Applications");
        if (lastCategory != null && !lastCategory.trim().isEmpty()) {
            projectCategoryCombo.setSelectedItem(lastCategory);
        }
    }

    private void browseForFolder() {
        String currentFolder = projectFolderField.getText();
        VirtualFile initialFile = null;
        
        if (currentFolder != null && !currentFolder.trim().isEmpty()) {
            initialFile = com.intellij.openapi.vfs.LocalFileSystem.getInstance().findFileByPath(currentFolder);
        }
        
        FileChooserDescriptor descriptor = new FileChooserDescriptor(
            false, true, false, false, false, false
        );
        descriptor.setTitle("Select Project Folder");
        descriptor.setDescription("Choose a folder where the new project will be created");
        
        VirtualFile selectedFile = FileChooser.chooseFile(descriptor, this, null, initialFile);
        if (selectedFile != null) {
            projectFolderField.setText(selectedFile.getPath());
            saveLastFolder(selectedFile.getPath());
            fireConfigChanged();
        }
    }

    /**
     * Load last used folder from preferences
     */
    private void loadLastFolder() {
        String lastFolder = preferences.get(PREF_LAST_FOLDER, "");
        if (lastFolder != null && !lastFolder.trim().isEmpty()) {
            projectFolderField.setText(lastFolder);
        }
    }

    /**
     * Save last used folder to preferences
     */
    private void saveLastFolder(String folderPath) {
        if (folderPath != null && !folderPath.trim().isEmpty()) {
            preferences.put(PREF_LAST_FOLDER, folderPath);
        }
    }

    private JLabel createSectionLabel(String text) {
        JBLabel label = new JBLabel(text);
        label.setFont(label.getFont().deriveFont(Font.BOLD, 13f));
        label.setBorder(BorderFactory.createEmptyBorder(5, 0, 5, 0));
        return label;
    }

    private JPanel createFieldPanel(String label, JComponent field) {
        JPanel panel = new JPanel(new BorderLayout(5, 0));
        // MODIFIED: Limit each row (label + field) to max 400px width
        panel.setMaximumSize(new Dimension(400, 30));
        panel.setPreferredSize(new Dimension(400, 30));
        
        JBLabel jLabel = new JBLabel(label);
        jLabel.setPreferredSize(new Dimension(120, 25));
        panel.add(jLabel, BorderLayout.WEST);
        panel.add(field, BorderLayout.CENTER);
        
        return panel;
    }
    
    private JPanel createCheckboxPanel(JCheckBox checkbox) {
        JPanel panel = new JPanel(new BorderLayout());
        // MODIFIED: Limit checkbox panel to max 400px width
        panel.setMaximumSize(new Dimension(400, 25));
        panel.setPreferredSize(new Dimension(400, 25));
        panel.add(checkbox, BorderLayout.WEST);
        return panel;
    }

    /**
     * Get the current project configuration from the UI
     */
    public ProjectConfig getProjectConfig() {
        ProjectConfig config = new ProjectConfig();

        // Get selected template information
        String selectedTypeName = (String) projectTypeCombo.getSelectedItem();
        if (selectedTypeName != null) {
            // Find the corresponding template index
            for (int i = 0; i < templateNames.length; i++) {
                if (templateNames[i].equals(selectedTypeName)) {
                    config.setTemplateInfo(
                        templateIds[i],
                        templateNames[i],
                        templateDescriptions[i],
                        templateTags[i]
                    );
                    break;
                }
            }
        }
        
        config.setProjectCategory((String) projectCategoryCombo.getSelectedItem());
        config.setProjectName(projectNameField.getText());
        config.setGroupId(groupIdField.getText());
        config.setArtifactId(artifactIdField.getText());
        config.setVersion(versionField.getText());
        config.setJavaVersion((String) javaVersionCombo.getSelectedItem());
        config.setBuildTool((String) buildToolCombo.getSelectedItem());
        config.setPackaging((String) packagingCombo.getSelectedItem());
        config.setDescription(descriptionField.getText());
        config.setProjectFolder(projectFolderField.getText());
        
        // Advanced configuration
        config.setFramework((String) frameworkCombo.getSelectedItem());
        config.setFrontend((String) frontendCombo.getSelectedItem());
        config.setApiStyle((String) apiStyleCombo.getSelectedItem());
        config.setSecurity((String) securityCombo.getSelectedItem());
        config.setDatabase((String) databaseCombo.getSelectedItem());
        
        // Feature flags
        config.setIncludeDocker(includeDockerCheckbox.isSelected());
        config.setIncludeKubernetes(includeKubernetesCheckbox.isSelected());
        config.setIncludeSwagger(includeSwaggerCheckbox.isSelected());
        config.setIncludeMetrics(includeMetricsCheckbox.isSelected());
        config.setIncludeTests(includeTestsCheckbox.isSelected());
        
        // Save the folder when getting config
        saveLastFolder(projectFolderField.getText());
        
        // Set LLM provider configuration (read from Settings/serviceFactory)
        LLMService.Provider provider = serviceFactory.getSelectedProvider();
        config.setProvider(provider);
        config.setModelName(serviceFactory.getSelectedModel(provider));
        config.setModelUrl(serviceFactory.getBaseUrl(provider));
        config.setApiKey(serviceFactory.getApiKey(provider));
        
        return config;
    }

    /**
     * Get the LLM service factory
     */
    public LLMServiceFactory getServiceFactory() {
        return serviceFactory;
    }

    /**
     * Reset all fields to default values
     */
    public void reset() {
        // Reset to default category
        projectCategoryCombo.setSelectedItem("Desktop Applications");
        
        // Project metadata
        projectNameField.setText("Demo Project");
        groupIdField.setText("com.example");
        artifactIdField.setText("demo");
        versionField.setText("1.0.0");
        descriptionField.setText("Demo project");
        projectFolderField.setText("");
        javaVersionCombo.setSelectedIndex(1); // Java 17
        buildToolCombo.setSelectedIndex(0);
        packagingCombo.setSelectedIndex(0);
        
        // Advanced configuration
        frameworkCombo.setSelectedIndex(0);
        frontendCombo.setSelectedIndex(0);
        apiStyleCombo.setSelectedIndex(0);
        securityCombo.setSelectedIndex(0);
        databaseCombo.setSelectedIndex(0);
        
        // Feature flags
        includeDockerCheckbox.setSelected(false);
        includeKubernetesCheckbox.setSelected(false);
        includeSwaggerCheckbox.setSelected(false);
        includeMetricsCheckbox.setSelected(false);
        includeTestsCheckbox.setSelected(true);
        
    }

    /**
     * Get the project type combo box
     */
    public ComboBox<String> getProjectTypeCombo() {
        return projectTypeCombo;
    }

    /**
     * Populate fields from a ProjectConfig object
     * Useful for loading saved configurations or syncing from Planning tab
     */
    public void populateFromConfig(ProjectConfig config) {
        if (config == null) return;
        suppressChangeEvents = true;
        try {
            // Project metadata
            if (config.getProjectName() != null) {
                projectNameField.setText(config.getProjectName());
            }
            if (config.getGroupId() != null) {
                groupIdField.setText(config.getGroupId());
            }
            if (config.getArtifactId() != null) {
                artifactIdField.setText(config.getArtifactId());
            }
            if (config.getVersion() != null) {
                versionField.setText(config.getVersion());
            }
            if (config.getDescription() != null) {
                descriptionField.setText(config.getDescription());
            }
            if (config.getProjectFolder() != null) {
                projectFolderField.setText(config.getProjectFolder());
            }
            
            // Build configuration
            if (config.getJavaVersion() != null) {
                javaVersionCombo.setSelectedItem(config.getJavaVersion());
            }
            if (config.getBuildTool() != null) {
                buildToolCombo.setSelectedItem(config.getBuildTool());
            }
            if (config.getPackaging() != null) {
                packagingCombo.setSelectedItem(config.getPackaging());
            }
            
            // Advanced configuration
            if (config.getFramework() != null) {
                frameworkCombo.setSelectedItem(config.getFramework());
            }
            if (config.getFrontend() != null) {
                frontendCombo.setSelectedItem(config.getFrontend());
            }
            if (config.getApiStyle() != null) {
                apiStyleCombo.setSelectedItem(config.getApiStyle());
            }
            if (config.getSecurity() != null) {
                securityCombo.setSelectedItem(config.getSecurity());
            }
            if (config.getDatabase() != null) {
                databaseCombo.setSelectedItem(config.getDatabase());
            }
            
            // Feature flags
            includeDockerCheckbox.setSelected(config.isIncludeDocker());
            includeKubernetesCheckbox.setSelected(config.isIncludeKubernetes());
            includeSwaggerCheckbox.setSelected(config.isIncludeSwagger());
            includeMetricsCheckbox.setSelected(config.isIncludeMetrics());
            includeTestsCheckbox.setSelected(config.isIncludeTests());
            
            // Project category and type - try to match
            if (config.getProjectCategory() != null) {
                projectCategoryCombo.setSelectedItem(config.getProjectCategory());
            }
            if (config.getProjectType() != null) {
                for (int i = 0; i < templateNames.length; i++) {
                    if (templateNames[i].toLowerCase().contains(config.getProjectType().toLowerCase()) ||
                        config.getProjectType().toLowerCase().contains(templateNames[i].toLowerCase())) {
                        projectTypeCombo.setSelectedItem(templateNames[i]);
                        break;
                    }
                }
            }
        } finally {
            suppressChangeEvents = false;
        }
    }

    /**
     * Utility method to capitalize string
     */
    private String capitalize(String str) {
        if (str == null || str.isEmpty()) {
            return str;
        }
        return str.substring(0, 1).toUpperCase() + str.substring(1).toLowerCase();
    }
}