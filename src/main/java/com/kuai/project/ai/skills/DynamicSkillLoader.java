package com.kuai.project.ai.skills;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.project.Project;
import com.kuai.project.ai.skills.definition.SkillDefinition;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Loads skills from JSON files
 */
public class DynamicSkillLoader {
    private static final Logger LOG = Logger.getInstance(DynamicSkillLoader.class);
    private static final String BUILTIN_SKILLS_PATH = "/builtin-skills/";
    private static final String USER_SKILLS_DIR = ".ai-skills";
    
    private final Project project;
    private final Gson gson;
    private final Map<String, SkillDefinition> loadedDefinitions;
    private final List<SkillChangeListener> listeners;
    
    public DynamicSkillLoader(Project project) {
        this.project = project;
        this.gson = new GsonBuilder().setPrettyPrinting().create();
        this.loadedDefinitions = new ConcurrentHashMap<>();
        this.listeners = new ArrayList<>();
    }
    
    /**
     * Load all skills from built-in and user directories
     */
    public Map<String, SkillDefinition> loadAllSkills() {
        loadedDefinitions.clear();
        
        // Load built-in skills from resources
        loadBuiltInSkills();
        
        // Load user skills from project .ai-skills directory
        loadUserSkills();
        
        LOG.info("Total skills loaded: " + loadedDefinitions.size());
        for (String id : loadedDefinitions.keySet()) {
            LOG.info("  - " + id + ": " + loadedDefinitions.get(id).getName());
        }
        
        return new HashMap<>(loadedDefinitions);
    }
    
    /**
     * Load built-in skills from JAR resources
     */
    private void loadBuiltInSkills() {
        String[] skillFiles = {
            "explain-code.json",
            "generate-test.json",
            "find-bugs.json",
            "refactor.json",
            "generate-docs.json",
            "optimize-code.json",
            "add-logging.json",
            "convert-language.json",
            "design-pattern.json",
            "exception-handling.json",
            "add-validation.json",
            "git-operations.json",
            "maven-build.json",
            "http-request.json",
            "docker-operations.json",
            "gradle-build.json",
            "npm-scripts.json"
        };
        
        for (String fileName : skillFiles) {
            try (InputStream is = getClass().getResourceAsStream(BUILTIN_SKILLS_PATH + fileName)) {
                if (is == null) {
                    LOG.warn("Could not find built-in skill: " + fileName);
                    continue;
                }
                
                String content = new String(is.readAllBytes(), StandardCharsets.UTF_8);
                SkillDefinition def = gson.fromJson(content, SkillDefinition.class);
                
                if (def != null && def.getId() != null) {
                    loadedDefinitions.put(def.getId(), def);
                    LOG.info("Loaded built-in skill: " + def.getName() + " (ID: " + def.getId() + ")");
                }
            } catch (Exception e) {
                LOG.error("Failed to load built-in skill: " + fileName, e);
            }
        }
    }
    
    /**
     * Load user skills from .ai-skills directory
     */
    private void loadUserSkills() {
        File userSkillsDir = getUserSkillsDirectory();
        if (!userSkillsDir.exists()) {
            userSkillsDir.mkdirs();
            createExampleSkill(userSkillsDir);
            return;
        }
        
        File[] jsonFiles = userSkillsDir.listFiles((dir, name) -> 
            name.endsWith(".json"));
        
        if (jsonFiles != null) {
            for (File file : jsonFiles) {
                try {
                    String content = Files.readString(file.toPath());
                    SkillDefinition def = gson.fromJson(content, SkillDefinition.class);
                    
                    if (def != null && def.getId() != null) {
                        loadedDefinitions.put(def.getId(), def);
                        LOG.info("Loaded user skill: " + def.getName() + " from " + file.getName());
                    }
                } catch (Exception e) {
                    LOG.error("Failed to load user skill from " + file.getName(), e);
                }
            }
        }
    }
    
    /**
     * Get user skills directory
     */
    private File getUserSkillsDirectory() {
        String basePath = project.getBasePath();
        if (basePath == null) {
            basePath = System.getProperty("user.home");
        }
        return new File(basePath, USER_SKILLS_DIR);
    }
    
    /**
     * Create example skill file
     */
    private void createExampleSkill(File dir) {
        File exampleFile = new File(dir, "example-skill.json");
        String example = """
            {
              "id": "example-skill",
              "name": "Example Skill",
              "description": "This is an example skill that users can customize",
              "category": "CODE_GENERATION",
              "complexity": "Medium",
              "tags": ["example", "template"],
              "template": "Create a {{language}} class named {{className}}",
              "parameters": [
                {
                  "name": "language",
                  "displayName": "Language",
                  "type": "ENUM",
                  "options": ["Java", "Kotlin", "Python"],
                  "defaultValue": "Java",
                  "required": true
                },
                {
                  "name": "className",
                  "displayName": "Class Name",
                  "type": "STRING",
                  "defaultValue": "MyClass",
                  "required": true
                }
              ]
            }
            """;
        
        try {
            Files.writeString(exampleFile.toPath(), example);
            LOG.info("Created example skill file");
        } catch (IOException e) {
            LOG.error("Failed to create example skill", e);
        }
    }
    
    /**
     * Get definition by ID
     */
    @Nullable
    public SkillDefinition getDefinition(String id) {
        return loadedDefinitions.get(id);
    }
    
    /**
     * Get all definitions
     */
    public Map<String, SkillDefinition> getAllDefinitions() {
        return new HashMap<>(loadedDefinitions);
    }
    
    /**
     * Add change listener
     */
    public void addSkillChangeListener(SkillChangeListener listener) {
        listeners.add(listener);
    }
    
    public interface SkillChangeListener {
        void onSkillChanged(String skillId, ChangeType type);
    }
    
    public enum ChangeType {
        ADDED, UPDATED, DELETED
    }
    
    /**
     * Stop watching (simplified - no file watching in this version)
     */
    public void stopWatching() {
        // No-op in simplified version
    }
}