package com.kuai.project.ai.skills;

/**
 * Code suggestion for insertion/replacement
 */
public class CodeSuggestion {
    private final String code;
    private final String description;
    private final int offset;
    private final boolean replaceSelection;

    public CodeSuggestion(String code, String description, int offset, boolean replaceSelection) {
        this.code = code;
        this.description = description;
        this.offset = offset;
        this.replaceSelection = replaceSelection;
    }

    public String getCode() { return code; }
    public String getDescription() { return description; }
    public int getOffset() { return offset; }
    public boolean isReplaceSelection() { return replaceSelection; }
}