package com.kuai.project.ai.skills;

/**
 * Categories for organizing skills
 */
public enum SkillCategory {
    CODE_ANALYSIS("Code Analysis", "🔍"),
    CODE_GENERATION("Code Generation", "✨"),
    REFACTORING("Refactoring", "🔄"),
    DEBUGGING("Debugging", "🐛"),
    DOCUMENTATION("Documentation", "📝"),
    TESTING("Testing", "🧪"),
    EXPLANATION("Explanation", "💡"),
    PROJECT("Project", "📁"),
    CHAT("General Chat", "💬");

    private final String displayName;
    private final String icon;

    SkillCategory(String displayName, String icon) {
        this.displayName = displayName;
        this.icon = icon;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getIcon() {
        return icon;
    }

    @Override
    public String toString() {
        return displayName;
    }
}