package com.kuai.project.ai.skills;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Result of skill execution with multiple output types
 */
public class SkillResult {
    private final ResultType type;
    private final String text;
    private final List<CodeSuggestion> suggestions;
    private final List<FileChange> fileChanges;
    private final Map<String, Object> metadata;

    private SkillResult(Builder builder) {
        this.type = builder.type;
        this.text = builder.text;
        this.suggestions = builder.suggestions;
        this.fileChanges = builder.fileChanges;
        this.metadata = builder.metadata;
    }

    public enum ResultType {
        TEXT,           // Just text response
        CODE_SUGGESTION, // Code suggestions to insert/replace
        FILE_CREATION,   // New files to create
        FILE_MODIFICATION, // Changes to existing files
        MULTIPLE         // Combination of above
    }

    public ResultType getType() { return type; }
    public String getText() { return text; }
    public List<CodeSuggestion> getSuggestions() { return suggestions; }
    public List<FileChange> getFileChanges() { return fileChanges; }
    public Map<String, Object> getMetadata() { return metadata; }

    public static class Builder {
        private ResultType type = ResultType.TEXT;
        private String text;
        private List<CodeSuggestion> suggestions = new ArrayList<>();
        private List<FileChange> fileChanges = new ArrayList<>();
        private Map<String, Object> metadata = new HashMap<>();

        public Builder text(String text) {
            this.type = ResultType.TEXT;
            this.text = text;
            return this;
        }

        public Builder suggestion(CodeSuggestion suggestion) {
            this.type = ResultType.CODE_SUGGESTION;
            this.suggestions.add(suggestion);
            return this;
        }

        public Builder suggestions(List<CodeSuggestion> suggestions) {
            this.type = ResultType.CODE_SUGGESTION;
            this.suggestions.addAll(suggestions);
            return this;
        }

        public Builder fileChange(FileChange change) {
            this.type = ResultType.FILE_MODIFICATION;
            this.fileChanges.add(change);
            return this;
        }

        public Builder fileChanges(List<FileChange> changes) {
            this.type = ResultType.FILE_MODIFICATION;
            this.fileChanges.addAll(changes);
            return this;
        }

        public Builder multiple() {
            this.type = ResultType.MULTIPLE;
            return this;
        }

        public Builder metadata(String key, Object value) {
            this.metadata.put(key, value);
            return this;
        }

        public SkillResult build() {
            return new SkillResult(this);
        }
    }
}