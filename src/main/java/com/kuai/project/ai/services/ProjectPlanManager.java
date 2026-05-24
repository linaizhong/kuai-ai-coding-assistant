package com.kuai.project.ai.services;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.intellij.openapi.project.Project;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Manages project plans - creation, saving, loading, exporting
 */
public class ProjectPlanManager {
    
    private static final String PLANS_DIR = ".ai-plans";
    private static final Gson gson = new GsonBuilder().setPrettyPrinting().create();
    
    private final Project project;
    private final String plansPath;
    
    public ProjectPlanManager(Project project) {
        this.project = project;
        this.plansPath = project.getBasePath() + File.separator + PLANS_DIR;
        
        // Create plans directory
        try {
            Files.createDirectories(Paths.get(plansPath));
        } catch (IOException e) {
            System.err.println("Failed to create plans directory: " + e.getMessage());
        }
    }
    
    /**
     * Represents a project plan
     */
    public static class ProjectPlan {
        private String id;
        private String projectName;
        private String projectType;
        private long createdAt;
        private long updatedAt;
        private String planContent;
        private List<QAPair> qaHistory;
        private Map<String, String> metadata;
        
        public ProjectPlan() {
            this.id = UUID.randomUUID().toString();
            this.createdAt = System.currentTimeMillis();
            this.updatedAt = System.currentTimeMillis();
            this.qaHistory = new ArrayList<>();
            this.metadata = new HashMap<>();
        }
        
        public ProjectPlan(String projectType) {
            this();
            this.projectType = projectType;
            this.projectName = "Untitled Project";
        }
        
        // Getters and setters
        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        
        public String getProjectName() { return projectName; }
        public void setProjectName(String projectName) { 
            this.projectName = projectName;
            this.updatedAt = System.currentTimeMillis();
        }
        
        public String getProjectType() { return projectType; }
        public void setProjectType(String projectType) { this.projectType = projectType; }
        
        public long getCreatedAt() { return createdAt; }
        public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }
        
        public long getUpdatedAt() { return updatedAt; }
        public void setUpdatedAt(long updatedAt) { this.updatedAt = updatedAt; }
        
        public String getPlanContent() { return planContent; }
        public void setPlanContent(String planContent) { 
            this.planContent = planContent;
            this.updatedAt = System.currentTimeMillis();
        }
        
        public List<QAPair> getQaHistory() { return qaHistory; }
        public void setQaHistory(List<?> qaHistory) {
            this.qaHistory = new ArrayList<>();
            // Handle conversion from raw list to QAPair list
            for (Object item : qaHistory) {
                if (item instanceof QAPair) {
                    this.qaHistory.add((QAPair) item);
                }
            }
        }
        
        public Map<String, String> getMetadata() { return metadata; }
        public void setMetadata(Map<String, String> metadata) { this.metadata = metadata; }
    }
    
    /**
     * Represents a Q&A pair in the planning session
     */
    public static class QAPair {
        private String question;
        private String answer;
        
        public QAPair() {}
        
        public QAPair(String question, String answer) {
            this.question = question;
            this.answer = answer;
        }
        
        public String getQuestion() { return question; }
        public void setQuestion(String question) { this.question = question; }
        
        public String getAnswer() { return answer; }
        public void setAnswer(String answer) { this.answer = answer; }
    }
    
    /**
     * Create a new project plan
     */
    public ProjectPlan createNewPlan(String projectType) {
        return new ProjectPlan(projectType);
    }
    
    /**
     * Save a plan to disk
     */
    public void savePlan(ProjectPlan plan) throws IOException {
        if (plan.getId() == null || plan.getId().isEmpty()) {
            plan.setId(UUID.randomUUID().toString());
        }
        
        plan.setUpdatedAt(System.currentTimeMillis());
        
        String filename = plan.getId() + ".json";
        Path filePath = Paths.get(plansPath, filename);
        
        String json = gson.toJson(plan);
        Files.write(filePath, json.getBytes());
    }
    
    /**
     * Load a plan from disk
     */
    public ProjectPlan loadPlan(String planId) throws IOException {
        String filename = planId + ".json";
        Path filePath = Paths.get(plansPath, filename);
        
        if (!Files.exists(filePath)) {
            throw new IOException("Plan not found: " + planId);
        }
        
        String json = new String(Files.readAllBytes(filePath));
        return gson.fromJson(json, ProjectPlan.class);
    }
    
    /**
     * Get all saved plans
     */
    public List<ProjectPlan> getAllPlans() {
        List<ProjectPlan> plans = new ArrayList<>();
        
        try {
            Files.list(Paths.get(plansPath))
                .filter(path -> path.toString().endsWith(".json"))
                .forEach(path -> {
                    try {
                        String json = new String(Files.readAllBytes(path));
                        ProjectPlan plan = gson.fromJson(json, ProjectPlan.class);
                        plans.add(plan);
                    } catch (IOException e) {
                        System.err.println("Failed to load plan: " + e.getMessage());
                    }
                });
        } catch (IOException e) {
            System.err.println("Failed to list plans: " + e.getMessage());
        }
        
        // Sort by updated date, most recent first
        plans.sort((p1, p2) -> Long.compare(p2.getUpdatedAt(), p1.getUpdatedAt()));
        
        return plans;
    }
    
    /**
     * Delete a plan
     */
    public void deletePlan(String planId) throws IOException {
        String filename = planId + ".json";
        Path filePath = Paths.get(plansPath, filename);
        
        if (Files.exists(filePath)) {
            Files.delete(filePath);
        }
    }
    
    /**
     * Export plan to markdown file
     */
    public void exportPlan(ProjectPlan plan, String exportPath) throws IOException {
        StringBuilder markdown = new StringBuilder();
        
        // Header
        markdown.append("# ").append(plan.getProjectName()).append("\n\n");
        markdown.append("**Project Type:** ").append(plan.getProjectType()).append("\n");
        markdown.append("**Created:** ").append(new Date(plan.getCreatedAt())).append("\n");
        markdown.append("**Last Updated:** ").append(new Date(plan.getUpdatedAt())).append("\n\n");
        markdown.append("---\n\n");
        
        // Q&A Session
        markdown.append("## Planning Session Q&A\n\n");
        int qNum = 1;
        for (QAPair qa : plan.getQaHistory()) {
            markdown.append("### Question ").append(qNum).append("\n");
            markdown.append(qa.getQuestion()).append("\n\n");
            markdown.append("**Answer:**\n");
            markdown.append(qa.getAnswer()).append("\n\n");
            qNum++;
        }
        
        markdown.append("---\n\n");
        
        // Plan Content
        markdown.append("## Project Plan\n\n");
        markdown.append(plan.getPlanContent()).append("\n");
        
        // Write to file
        Files.write(Paths.get(exportPath), markdown.toString().getBytes());
    }
    
    /**
     * Export plan to JSON file
     */
    public void exportPlanAsJson(ProjectPlan plan, String exportPath) throws IOException {
        String json = gson.toJson(plan);
        Files.write(Paths.get(exportPath), json.getBytes());
    }
    
    /**
     * Import plan from JSON file
     */
    public ProjectPlan importPlan(String importPath) throws IOException {
        String json = new String(Files.readAllBytes(Paths.get(importPath)));
        ProjectPlan plan = gson.fromJson(json, ProjectPlan.class);
        
        // Generate new ID to avoid conflicts
        plan.setId(UUID.randomUUID().toString());
        plan.setCreatedAt(System.currentTimeMillis());
        plan.setUpdatedAt(System.currentTimeMillis());
        
        savePlan(plan);
        return plan;
    }
    
    /**
     * Duplicate an existing plan
     */
    public ProjectPlan duplicatePlan(String planId, String newName) throws IOException {
        ProjectPlan original = loadPlan(planId);
        
        ProjectPlan copy = new ProjectPlan(original.getProjectType());
        copy.setProjectName(newName);
        copy.setPlanContent(original.getPlanContent());
        copy.setQaHistory(original.getQaHistory());
        copy.getMetadata().putAll(original.getMetadata());
        
        savePlan(copy);
        return copy;
    }
    
    /**
     * Search plans by keyword
     */
    public List<ProjectPlan> searchPlans(String query) {
        String lowerQuery = query.toLowerCase();
        return getAllPlans().stream()
            .filter(plan -> 
                plan.getProjectName().toLowerCase().contains(lowerQuery) ||
                plan.getProjectType().toLowerCase().contains(lowerQuery) ||
                (plan.getPlanContent() != null && plan.getPlanContent().toLowerCase().contains(lowerQuery))
            )
            .collect(Collectors.toList());
    }
    
    /**
     * Get the plans directory path
     */
    public String getPlansPath() {
        return plansPath;
    }
}