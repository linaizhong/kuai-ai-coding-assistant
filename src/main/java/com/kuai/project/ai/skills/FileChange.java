package com.kuai.project.ai.skills;

/**
 * File change (create/modify)
 */
public class FileChange {
    private final ChangeType type;
    private final String path;
    private final String content;
    private final String oldContent;

    public enum ChangeType { CREATE, MODIFY, DELETE }

    public FileChange(ChangeType type, String path, String content, String oldContent) {
        this.type = type;
        this.path = path;
        this.content = content;
        this.oldContent = oldContent;
    }

    public ChangeType getType() { return type; }
    public String getPath() { return path; }
    public String getContent() { return content; }
    public String getOldContent() { return oldContent; }
}