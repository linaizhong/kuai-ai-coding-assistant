package com.kuai.project.ai.skills;

import com.intellij.openapi.Disposable;
import com.intellij.openapi.components.Service;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.project.Project;
import com.kuai.project.ai.skills.debugging.UniversalDebugSkill;
import com.kuai.project.ai.skills.debugging.PerformanceDebugSkill;
import com.kuai.project.ai.skills.definition.SkillDefinition;
import com.kuai.project.ai.skills.external.complex.FullStackDeploySkill;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
public final class SkillManager implements Disposable {
    private static final Logger LOG = Logger.getInstance(SkillManager.class);
    
    private final Project project;
    private final DynamicSkillLoader skillLoader;
    private final Map<String, Skill> skillInstances;
    private final Map<String, SkillMetadata> skillMetadata;
    private final List<SkillsReloadListener> reloadListeners;
    
    public interface SkillsReloadListener {
        void onSkillsReloaded();
    }
    
    public SkillManager(@NotNull Project project) {
        this.project = project;
        this.skillLoader = new DynamicSkillLoader(project);
        this.skillInstances = new ConcurrentHashMap<>();
        this.skillMetadata = new ConcurrentHashMap<>();
        this.reloadListeners = new ArrayList<>();
        
        // Load all skills
        reloadSkills();
        
        // Listen for changes
        skillLoader.addSkillChangeListener((skillId, type) -> {
            LOG.info("Skill changed: " + skillId + " (" + type + ")");
            reloadSkills();
        });
    }
    
    /**
     * Reload all skills from all sources
     */
    public void reloadSkills() {
        LOG.info("Reloading skills...");
        
        // Clear existing data
        skillMetadata.clear();
        skillInstances.clear();
        
        // 1. Load ALL JSON skills from DynamicSkillLoader (this includes all 17 skills)
        Map<String, SkillDefinition> jsonSkills = skillLoader.loadAllSkills();
        for (SkillDefinition def : jsonSkills.values()) {
            try {
                skillMetadata.put(def.getId(), new SkillMetadata(
                    def.getId(),
                    def.getName(),
                    def.getDescription(),
                    SkillCategory.valueOf(def.getCategory()),
                    def.getComplexity() != null ? def.getComplexity() : "Medium",
                    def.getTags() != null ? def.getTags().toArray(new String[0]) : new String[0]
                ));
                LOG.debug("Loaded JSON skill: " + def.getId());
            } catch (IllegalArgumentException e) {
                LOG.error("Invalid category for skill " + def.getId() + ": " + def.getCategory(), e);
            }
        }
        
        // 2. Add the ONE Java skill (FullStackDeploy)
        skillMetadata.put("fullstack-deploy", new SkillMetadata(
            "fullstack-deploy",
            "Full Stack Deployment",
            "Complete deployment pipeline: Git → Build → Docker → Push → Deploy",
            SkillCategory.CODE_GENERATION,
            "Complex",
            new String[]{"devops", "deployment", "ci/cd", "docker", "kubernetes", "automation"}
        ));
        LOG.info("Added Java skill: fullstack-deploy");

        skillMetadata.put("universal-debug", new SkillMetadata(
                "universal-debug",
                "Universal Debugger",
                "Debug code, analyze exceptions, and suggest fixes. Can read from editor or console output.",
                SkillCategory.DEBUGGING,
                "Medium",
                new String[]{"debug", "debugging", "exception", "error", "stacktrace", "console", "fix", "universal"}
        ));
        
        LOG.info("Total skills loaded: " + skillMetadata.size());
        notifyReloadListeners();
    }
    
    /**
     * Get all available skills (metadata only)
     */
    public List<SkillMetadata> getAllSkillMetadata() {
        return new ArrayList<>(skillMetadata.values())
            .stream()
            .sorted(Comparator.comparing(SkillMetadata::getName))
            .collect(Collectors.toList());
    }
    
    /**
     * Get skills by category
     */
    public List<SkillMetadata> getSkillsByCategory(SkillCategory category) {
        return skillMetadata.values().stream()
            .filter(m -> m.getCategory() == category)
            .sorted(Comparator.comparing(SkillMetadata::getName))
            .collect(Collectors.toList());
    }
    
    /**
     * Search skills by query
     */
    public List<SkillMetadata> searchSkills(String query) {
        if (query == null || query.trim().isEmpty()) {
            return getAllSkillMetadata();
        }
        
        String lowerQuery = query.toLowerCase();
        return skillMetadata.values().stream()
            .filter(m -> 
                m.getName().toLowerCase().contains(lowerQuery) ||
                m.getDescription().toLowerCase().contains(lowerQuery) ||
                Arrays.stream(m.getTags()).anyMatch(t -> t.toLowerCase().contains(lowerQuery))
            )
            .sorted(Comparator.comparing(SkillMetadata::getName))
            .collect(Collectors.toList());
    }
    
    /**
     * Load a skill by ID (lazy loading)
     */
    @Nullable
    public Skill loadSkill(String skillId) {
        // Check cache first
        if (skillInstances.containsKey(skillId)) {
            return skillInstances.get(skillId);
        }
        
        // SPECIAL CASE: Handle the one Java skill
        if ("fullstack-deploy".equals(skillId)) {
            FullStackDeploySkill skill = new FullStackDeploySkill(project);
            skillInstances.put(skillId, skill);
            LOG.info("Loaded Java skill: " + skillId);
            return skill;
        }

        if ("universal-debug".equals(skillId)) {
            return new UniversalDebugSkill(project);
        }

        // Performance debug: Java-backed skill so "Current Method" and "Current Class"
        // actually read code from the PSI tree instead of relying on a manual selection.
        if (PerformanceDebugSkill.SKILL_ID.equals(skillId)) {
            return new PerformanceDebugSkill(project);
        }

        // Handle all JSON skills (the other 17)
        SkillDefinition def = skillLoader.getDefinition(skillId);
        if (def != null) {
            DynamicSkill dynamicSkill = new DynamicSkill(project, def);
            skillInstances.put(skillId, dynamicSkill);
            LOG.info("Loaded JSON skill: " + skillId);
            return dynamicSkill;
        }
        
        LOG.warn("No skill found for ID: " + skillId);
        return null;
    }
    
    /**
     * Find applicable skills for a context
     */
    public List<SkillMetadata> findApplicableSkills(SkillContext context) {
        List<SkillMetadata> applicable = new ArrayList<>();
        
        for (SkillMetadata meta : skillMetadata.values()) {
            Skill skill = loadSkill(meta.getId());
            if (skill != null && skill.isApplicable(context)) {
                applicable.add(meta);
            }
        }
        
        return applicable;
    }
    
    /**
     * Add reload listener
     */
    public void addReloadListener(SkillsReloadListener listener) {
        reloadListeners.add(listener);
    }
    
    /**
     * Remove reload listener
     */
    public void removeReloadListener(SkillsReloadListener listener) {
        reloadListeners.remove(listener);
    }
    
    private void notifyReloadListeners() {
        for (SkillsReloadListener listener : reloadListeners) {
            try {
                listener.onSkillsReloaded();
            } catch (Exception e) {
                LOG.error("Error notifying reload listener", e);
            }
        }
    }
    
    @Override
    public void dispose() {
        skillLoader.stopWatching();
        skillInstances.clear();
        skillMetadata.clear();
        reloadListeners.clear();
    }
    
    /**
     * Skill metadata for UI
     */
    public static class SkillMetadata {
        private final String id;
        private final String name;
        private final String description;
        private final SkillCategory category;
        private final String complexity;
        private final String[] tags;
        
        public SkillMetadata(String id, String name, String description, 
                            SkillCategory category, String complexity, String[] tags) {
            this.id = id;
            this.name = name;
            this.description = description;
            this.category = category;
            this.complexity = complexity;
            this.tags = tags != null ? tags : new String[0];
        }
        
        public String getId() { return id; }
        public String getName() { return name; }
        public String getDescription() { return description; }
        public SkillCategory getCategory() { return category; }
        public String getComplexity() { return complexity; }
        public String[] getTags() { return tags; }
    }
}