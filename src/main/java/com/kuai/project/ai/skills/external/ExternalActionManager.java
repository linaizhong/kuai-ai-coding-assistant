package com.kuai.project.ai.skills.external;

import com.intellij.openapi.components.Service;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.project.Project;
import java.util.HashMap;
import java.util.Map;
import java.util.prefs.Preferences;

@Service
public final class ExternalActionManager {
    private static final Logger LOG = Logger.getInstance(ExternalActionManager.class);
    
    private final Project project;
    private final Preferences preferences;
    private final Map<String, ToolConfig> toolConfigs;
    private final CommandExecutor commandExecutor;
    
    public static class ToolConfig {
        private final String name;
        private final String defaultPath;
        private String customPath;
        
        public ToolConfig(String name, String defaultPath) {
            this.name = name;
            this.defaultPath = defaultPath;
        }
        
        public String getName() { return name; }
        public String getDefaultPath() { return defaultPath; }
        public String getCustomPath() { return customPath; }
        public void setCustomPath(String path) { this.customPath = path; }
    }
    
    public ExternalActionManager(Project project) {
        this.project = project;
        this.preferences = Preferences.userNodeForPackage(getClass());
        this.commandExecutor = new CommandExecutor();
        this.toolConfigs = new HashMap<>();
        initializeDefaultTools();
        loadCustomPaths();
    }
    
    private void initializeDefaultTools() {
        toolConfigs.put("git", new ToolConfig("Git", "git"));
        toolConfigs.put("mvn", new ToolConfig("Maven", "mvn"));
        toolConfigs.put("gradle", new ToolConfig("Gradle", "gradle"));
        toolConfigs.put("docker", new ToolConfig("Docker", "docker"));
        toolConfigs.put("npm", new ToolConfig("npm", "npm"));
        toolConfigs.put("curl", new ToolConfig("curl", "curl"));
    }
    
    private void loadCustomPaths() {
        for (String toolName : toolConfigs.keySet()) {
            String path = preferences.get("tool.path." + toolName, null);
            if (path != null && !path.isEmpty()) {
                toolConfigs.get(toolName).setCustomPath(path);
                LOG.info("Loaded custom path for " + toolName + ": " + path);
            }
        }
    }
    
    public String getToolPath(String toolName) {
        ToolConfig config = toolConfigs.get(toolName);
        if (config == null) return null;
        return config.getCustomPath() != null ? config.getCustomPath() : config.getDefaultPath();
    }
    
    public void setToolPath(String toolName, String path) {
        ToolConfig config = toolConfigs.get(toolName);
        if (config != null) {
            config.setCustomPath(path);
            preferences.put("tool.path." + toolName, path);
            LOG.info("Set custom path for " + toolName + ": " + path);
        }
    }
    
    public boolean isToolAvailable(String toolName) {
        String path = getToolPath(toolName);
        if (path == null) return false;
        return commandExecutor.isCommandAvailable(path);
    }
    
    public Map<String, ToolConfig> getAllTools() {
        return new HashMap<>(toolConfigs);
    }
}