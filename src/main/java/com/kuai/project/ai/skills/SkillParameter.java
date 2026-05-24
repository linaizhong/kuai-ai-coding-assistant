package com.kuai.project.ai.skills;

/**
 * Parameter definition for skills
 */
public class SkillParameter {
    private final String name;
    private final String displayName;
    private final ParameterType type;
    private final boolean required;
    private final String defaultValue;
    private final String description;
    private final String[] options;

    private SkillParameter(Builder builder) {
        this.name = builder.name;
        this.displayName = builder.displayName;
        this.type = builder.type;
        this.required = builder.required;
        this.defaultValue = builder.defaultValue;
        this.description = builder.description;
        this.options = builder.options;
    }

    public enum ParameterType {
        STRING, TEXT, NUMBER, BOOLEAN, ENUM, CODE_SELECTION, FILE_PATH
    }

    public String getName() { return name; }
    public String getDisplayName() { return displayName; }
    public ParameterType getType() { return type; }
    public boolean isRequired() { return required; }
    public String getDefaultValue() { return defaultValue; }
    public String getDescription() { return description; }
    public String[] getOptions() { return options; }

    public static class Builder {
        private String name;
        private String displayName;
        private ParameterType type = ParameterType.STRING;
        private boolean required = false;
        private String defaultValue = "";
        private String description = "";
        private String[] options = new String[0];

        public Builder name(String name) {
            this.name = name;
            return this;
        }

        public Builder displayName(String displayName) {
            this.displayName = displayName;
            return this;
        }

        public Builder type(ParameterType type) {
            this.type = type;
            return this;
        }

        public Builder required(boolean required) {
            this.required = required;
            return this;
        }

        public Builder defaultValue(String defaultValue) {
            this.defaultValue = defaultValue;
            return this;
        }

        public Builder description(String description) {
            this.description = description;
            return this;
        }

        public Builder options(String[] options) {
            this.options = options;
            return this;
        }

        public SkillParameter build() {
            if (name == null || name.isEmpty()) {
                throw new IllegalStateException("Parameter name is required");
            }
            if (displayName == null) {
                displayName = name;
            }
            return new SkillParameter(this);
        }
    }
}