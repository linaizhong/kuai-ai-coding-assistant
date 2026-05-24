package com.kuai.project.ai.debug;

import com.intellij.openapi.editor.Document;
import com.intellij.psi.PsiFile;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Represents the complete context of an error for AI analysis
 */
public class ErrorContext {
    
    public enum ErrorType {
        COMPILATION_ERROR("Compilation Error", "🔴"),
        RUNTIME_EXCEPTION("Runtime Exception", "⚠️"),
        TEST_FAILURE("Test Failure", "❌"),
        MANUAL_SUBMISSION("Manual Debug", "🐛");
        
        private final String displayName;
        private final String icon;
        
        ErrorType(String displayName, String icon) {
            this.displayName = displayName;
            this.icon = icon;
        }
        
        public String getDisplayName() { return displayName; }
        public String getIcon() { return icon; }
    }
    
    // Error identification
    private String errorId;
    private ErrorType errorType;
    private long timestamp;
    
    // Error details
    private String errorMessage;
    private String fullErrorText;
    private List<String> stackTrace;
    private String errorLocation; // File:Line
    
    // Source code context
    private String fileName;
    private String filePath;
    private int errorLine;
    private int errorColumn;
    private String sourceCode; // Full file content
    private String problemCode; // Just the problematic section
    private String surroundingCode; // Context around error
    
    // Project context
    private String projectName;
    private String projectType; // Maven, Gradle, etc.
    private String javaVersion;
    private List<String> dependencies;
    private Map<String, String> projectMetadata;
    
    // Git context (optional)
    private String recentChanges;
    private String currentBranch;
    
    // Additional context
    private PsiFile psiFile;
    private Document document;
    private String testName; // For test failures
    private String expectedVsActual; // For assertion errors
    
    public ErrorContext(ErrorType errorType, String errorMessage) {
        this.errorId = java.util.UUID.randomUUID().toString();
        this.errorType = errorType;
        this.errorMessage = errorMessage;
        this.timestamp = System.currentTimeMillis();
        this.stackTrace = new ArrayList<>();
        this.dependencies = new ArrayList<>();
        this.projectMetadata = new HashMap<>();
    }
    
    // Getters and Setters
    public String getErrorId() { return errorId; }
    public void setErrorId(String errorId) { this.errorId = errorId; }
    
    public ErrorType getErrorType() { return errorType; }
    public void setErrorType(ErrorType errorType) { this.errorType = errorType; }
    
    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }
    
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    
    public String getFullErrorText() { return fullErrorText; }
    public void setFullErrorText(String fullErrorText) { this.fullErrorText = fullErrorText; }
    
    public List<String> getStackTrace() { return stackTrace; }
    public void setStackTrace(List<String> stackTrace) { this.stackTrace = stackTrace; }
    public void addStackTraceLine(String line) { this.stackTrace.add(line); }
    
    public String getErrorLocation() { return errorLocation; }
    public void setErrorLocation(String errorLocation) { this.errorLocation = errorLocation; }
    
    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }
    
    public String getFilePath() { return filePath; }
    public void setFilePath(String filePath) { this.filePath = filePath; }
    
    public int getErrorLine() { return errorLine; }
    public void setErrorLine(int errorLine) { this.errorLine = errorLine; }
    
    public int getErrorColumn() { return errorColumn; }
    public void setErrorColumn(int errorColumn) { this.errorColumn = errorColumn; }
    
    public String getSourceCode() { return sourceCode; }
    public void setSourceCode(String sourceCode) { this.sourceCode = sourceCode; }
    
    public String getProblemCode() { return problemCode; }
    public void setProblemCode(String problemCode) { this.problemCode = problemCode; }
    
    public String getSurroundingCode() { return surroundingCode; }
    public void setSurroundingCode(String surroundingCode) { this.surroundingCode = surroundingCode; }
    
    public String getProjectName() { return projectName; }
    public void setProjectName(String projectName) { this.projectName = projectName; }
    
    public String getProjectType() { return projectType; }
    public void setProjectType(String projectType) { this.projectType = projectType; }
    
    public String getJavaVersion() { return javaVersion; }
    public void setJavaVersion(String javaVersion) { this.javaVersion = javaVersion; }
    
    public List<String> getDependencies() { return dependencies; }
    public void setDependencies(List<String> dependencies) { this.dependencies = dependencies; }
    public void addDependency(String dependency) { this.dependencies.add(dependency); }
    
    public Map<String, String> getProjectMetadata() { return projectMetadata; }
    public void setProjectMetadata(Map<String, String> projectMetadata) { this.projectMetadata = projectMetadata; }
    public void addMetadata(String key, String value) { this.projectMetadata.put(key, value); }
    
    public String getRecentChanges() { return recentChanges; }
    public void setRecentChanges(String recentChanges) { this.recentChanges = recentChanges; }
    
    public String getCurrentBranch() { return currentBranch; }
    public void setCurrentBranch(String currentBranch) { this.currentBranch = currentBranch; }
    
    public PsiFile getPsiFile() { return psiFile; }
    public void setPsiFile(PsiFile psiFile) { this.psiFile = psiFile; }
    
    public Document getDocument() { return document; }
    public void setDocument(Document document) { this.document = document; }
    
    public String getTestName() { return testName; }
    public void setTestName(String testName) { this.testName = testName; }
    
    public String getExpectedVsActual() { return expectedVsActual; }
    public void setExpectedVsActual(String expectedVsActual) { this.expectedVsActual = expectedVsActual; }
    
    /**
     * Get a short summary for display
     */
    public String getShortSummary() {
        return String.format("%s: %s (%s:%d)",
            errorType.getIcon(),
            errorMessage.length() > 50 ? errorMessage.substring(0, 50) + "..." : errorMessage,
            fileName != null ? fileName : "Unknown",
            errorLine
        );
    }
    
    /**
     * Check if this context has enough information for AI analysis
     */
    public boolean isComplete() {
        return errorMessage != null && !errorMessage.isEmpty() &&
               (sourceCode != null || problemCode != null);
    }
    
    @Override
    public String toString() {
        return String.format("ErrorContext{type=%s, message='%s', file=%s, line=%d}",
            errorType, errorMessage, fileName, errorLine);
    }
}