package com.kuai.project.ai.debug;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.compiler.CompileContext;
import com.intellij.openapi.compiler.CompilerMessage;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import com.intellij.openapi.fileEditor.FileEditorManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.roots.ProjectRootManager;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.PsiDocumentManager;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiManager;

import java.util.Arrays;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Collects comprehensive context information about errors
 */
public class ErrorContextCollector {
    
    private final Project project;
    
    public ErrorContextCollector(Project project) {
        this.project = project;
    }
    
    /**
     * Collect context from a compilation error
     */
    public ErrorContext collectFromCompilationError(CompilerMessage message, CompileContext context) {
        ErrorContext errorContext = new ErrorContext(
            ErrorContext.ErrorType.COMPILATION_ERROR,
            message.getMessage()
        );
        
        // Basic error info
        errorContext.setFullErrorText(message.getMessage());
        
        VirtualFile file = message.getVirtualFile();
        if (file != null) {
            errorContext.setFileName(file.getName());
            errorContext.setFilePath(file.getPath());
            
            // Extract line and column from message text if available
            // CompilerMessage in newer APIs may not have direct getLine/getColumn
            int lineNumber = extractLineNumber(message);
            int columnNumber = extractColumnNumber(message);
            
            errorContext.setErrorLine(lineNumber);
            errorContext.setErrorColumn(columnNumber);
            errorContext.setErrorLocation(file.getName() + ":" + lineNumber);
            
            // Collect source code with read action
            AtomicReference<String> sourceCodeRef = new AtomicReference<>();
            AtomicReference<PsiFile> psiFileRef = new AtomicReference<>();
            
            ApplicationManager.getApplication().runReadAction(() -> {
                try {
                    Document document = FileDocumentManager.getInstance().getDocument(file);
                    if (document != null) {
                        errorContext.setDocument(document);
                        sourceCodeRef.set(document.getText());
                        
                        // Extract problematic code section
                        String problemCode = extractProblemCode(document, lineNumber);
                        errorContext.setProblemCode(problemCode);
                        
                        String surroundingCode = extractSurroundingCode(document, lineNumber);
                        errorContext.setSurroundingCode(surroundingCode);
                    }
                    
                    PsiFile psiFile = PsiManager.getInstance(project).findFile(file);
                    if (psiFile != null) {
                        psiFileRef.set(psiFile);
                    }
                } catch (Exception e) {
                    System.err.println("Error collecting source code: " + e.getMessage());
                }
            });
            
            errorContext.setSourceCode(sourceCodeRef.get());
            errorContext.setPsiFile(psiFileRef.get());
        }
        
        collectProjectContext(errorContext);
        collectGitContext(errorContext);
        
        return errorContext;
    }
    
    /**
     * Collect context from a runtime exception
     */
    public ErrorContext collectFromRuntimeException(String exceptionText) {
        // Parse exception text
        String[] lines = exceptionText.split("\n");
        String errorMessage = lines.length > 0 ? lines[0] : "Unknown exception";
        
        ErrorContext errorContext = new ErrorContext(
            ErrorContext.ErrorType.RUNTIME_EXCEPTION,
            errorMessage
        );
        
        errorContext.setFullErrorText(exceptionText);
        
        // Parse stack trace
        Pattern stackTracePattern = Pattern.compile("at ([\\w.$]+)\\(([^:]+):(\\d+)\\)");
        for (String line : lines) {
            if (line.trim().startsWith("at ")) {
                errorContext.addStackTraceLine(line.trim());
                
                // Try to find first occurrence in project code
                Matcher matcher = stackTracePattern.matcher(line);
                if (matcher.find() && errorContext.getErrorLine() == 0) {
                    String className = matcher.group(1);
                    String fileName = matcher.group(2);
                    int lineNumber = Integer.parseInt(matcher.group(3));
                    
                    if (!className.startsWith("java.") && !className.startsWith("javax.")) {
                        errorContext.setFileName(fileName);
                        errorContext.setErrorLine(lineNumber);
                        errorContext.setErrorLocation(fileName + ":" + lineNumber);
                        
                        // Try to find and load the file
                        findAndLoadSourceFile(errorContext, className, fileName, lineNumber);
                    }
                }
            }
        }
        
        collectProjectContext(errorContext);
        collectGitContext(errorContext);
        
        return errorContext;
    }
    
    /**
     * Collect context from a test failure
     */
    public ErrorContext collectFromTestFailure(String testName, String failureMessage, String stackTrace) {
        ErrorContext errorContext = new ErrorContext(
            ErrorContext.ErrorType.TEST_FAILURE,
            failureMessage
        );
        
        errorContext.setTestName(testName);
        errorContext.setFullErrorText(failureMessage + "\n" + stackTrace);
        
        // Parse expected vs actual for assertion errors
        if (failureMessage.contains("expected") && failureMessage.contains("but was")) {
            errorContext.setExpectedVsActual(failureMessage);
        }
        
        // Parse stack trace
        String[] lines = stackTrace.split("\n");
        for (String line : lines) {
            if (line.trim().startsWith("at ")) {
                errorContext.addStackTraceLine(line.trim());
            }
        }
        
        // Try to find test method location
        Pattern testLocationPattern = Pattern.compile("at ([\\w.$]+)\\.([\\w]+)\\(([^:]+):(\\d+)\\)");
        for (String line : lines) {
            Matcher matcher = testLocationPattern.matcher(line);
            if (matcher.find()) {
                String className = matcher.group(1);
                String methodName = matcher.group(2);
                String fileName = matcher.group(3);
                int lineNumber = Integer.parseInt(matcher.group(4));
                
                if (methodName.equals(testName) || className.endsWith("Test")) {
                    errorContext.setFileName(fileName);
                    errorContext.setErrorLine(lineNumber);
                    errorContext.setErrorLocation(fileName + ":" + lineNumber);
                    findAndLoadSourceFile(errorContext, className, fileName, lineNumber);
                    break;
                }
            }
        }
        
        collectProjectContext(errorContext);
        collectGitContext(errorContext);
        
        return errorContext;
    }
    
    /**
     * Collect context from manually submitted error
     */
    public ErrorContext collectFromManualSubmission(String errorText) {
        ErrorContext errorContext = new ErrorContext(
            ErrorContext.ErrorType.MANUAL_SUBMISSION,
            errorText.split("\n")[0]
        );
        
        errorContext.setFullErrorText(errorText);
        
        // Try to parse if it looks like a stack trace
        if (errorText.contains("at ") && errorText.contains(".java:")) {
            return collectFromRuntimeException(errorText);
        }
        
        // Try to get current editor context
        Editor editor = FileEditorManager.getInstance(project).getSelectedTextEditor();
        if (editor != null) {
            ApplicationManager.getApplication().runReadAction(() -> {
                Document document = editor.getDocument();
                PsiFile psiFile = PsiDocumentManager.getInstance(project).getPsiFile(document);
                
                if (psiFile != null) {
                    errorContext.setFileName(psiFile.getName());
                    errorContext.setFilePath(psiFile.getVirtualFile().getPath());
                    errorContext.setPsiFile(psiFile);
                    errorContext.setDocument(document);
                    errorContext.setSourceCode(document.getText());
                    
                    // Get current line
                    int caretOffset = editor.getCaretModel().getOffset();
                    int lineNumber = document.getLineNumber(caretOffset) + 1;
                    errorContext.setErrorLine(lineNumber);
                    errorContext.setErrorLocation(psiFile.getName() + ":" + lineNumber);
                    
                    String problemCode = extractProblemCode(document, lineNumber);
                    errorContext.setProblemCode(problemCode);
                    
                    String surroundingCode = extractSurroundingCode(document, lineNumber);
                    errorContext.setSurroundingCode(surroundingCode);
                }
            });
        }
        
        collectProjectContext(errorContext);
        collectGitContext(errorContext);
        
        return errorContext;
    }
    
    /**
     * Extract the problematic code section (single line or method)
     */
    private String extractProblemCode(Document document, int lineNumber) {
        try {
            if (lineNumber < 1 || lineNumber > document.getLineCount()) {
                return null;
            }
            
            int lineStartOffset = document.getLineStartOffset(lineNumber - 1);
            int lineEndOffset = document.getLineEndOffset(lineNumber - 1);
            return document.getText().substring(lineStartOffset, lineEndOffset);
        } catch (Exception e) {
            return null;
        }
    }
    
    /**
     * Extract code surrounding the error (±10 lines)
     */
    private String extractSurroundingCode(Document document, int lineNumber) {
        try {
            int startLine = Math.max(0, lineNumber - 11);
            int endLine = Math.min(document.getLineCount() - 1, lineNumber + 9);
            
            int startOffset = document.getLineStartOffset(startLine);
            int endOffset = document.getLineEndOffset(endLine);
            
            String code = document.getText().substring(startOffset, endOffset);
            
            // Add line numbers
            StringBuilder numbered = new StringBuilder();
            String[] lines = code.split("\n");
            for (int i = 0; i < lines.length; i++) {
                int actualLine = startLine + i + 1;
                String marker = actualLine == lineNumber ? ">>> " : "    ";
                numbered.append(String.format("%s%4d: %s\n", marker, actualLine, lines[i]));
            }
            
            return numbered.toString();
        } catch (Exception e) {
            return null;
        }
    }
    
    /**
     * Find and load source file from class name
     */
    private void findAndLoadSourceFile(ErrorContext context, String className, String fileName, int lineNumber) {
        ApplicationManager.getApplication().runReadAction(() -> {
            try {
                // Search project source roots for the file
                VirtualFile[] sourceRoots = ProjectRootManager.getInstance(project).getContentSourceRoots();
                for (VirtualFile root : sourceRoots) {
                    VirtualFile file = root.findFileByRelativePath(className.replace('.', '/') + ".java");
                    if (file != null && file.exists()) {
                        Document document = FileDocumentManager.getInstance().getDocument(file);
                        PsiFile psiFile = PsiManager.getInstance(project).findFile(file);
                        
                        if (document != null) {
                            context.setDocument(document);
                            context.setSourceCode(document.getText());
                            context.setProblemCode(extractProblemCode(document, lineNumber));
                            context.setSurroundingCode(extractSurroundingCode(document, lineNumber));
                        }
                        
                        if (psiFile != null) {
                            context.setPsiFile(psiFile);
                            context.setFilePath(file.getPath());
                        }
                        break;
                    }
                }
            } catch (Exception e) {
                System.err.println("Error finding source file: " + e.getMessage());
            }
        });
    }
    
    /**
     * Collect project metadata
     */
    private void collectProjectContext(ErrorContext context) {
        context.setProjectName(project.getName());
        context.setProjectType(detectProjectType());
        context.addMetadata("projectPath", project.getBasePath());
        
        // Detect Java version
        try {
            String javaVersion = System.getProperty("java.version");
            context.setJavaVersion(javaVersion);
        } catch (Exception e) {
            context.setJavaVersion("Unknown");
        }
        
        // TODO: Collect key dependencies from pom.xml or build.gradle
        // This would require parsing the build file
    }
    
    /**
     * Detect project type (Maven, Gradle, etc.)
     */
    private String detectProjectType() {
        String basePath = project.getBasePath();
        if (basePath != null) {
            if (new java.io.File(basePath, "pom.xml").exists()) {
                return "Maven";
            } else if (new java.io.File(basePath, "build.gradle").exists() ||
                       new java.io.File(basePath, "build.gradle.kts").exists()) {
                return "Gradle";
            }
        }
        return "Java Project";
    }
    
    /**
     * Collect Git context (current branch, recent changes)
     * Git support optional - requires git4idea plugin
     */
    private void collectGitContext(ErrorContext context) {
        try {
            // Git integration optional - if git4idea not available, skip
            // You can enable this by adding 'git4idea' to intellij.plugins in build.gradle
            context.setCurrentBranch("N/A");
        } catch (Exception e) {
            // Git not available or error - silently ignore
            context.setCurrentBranch("No Git");
        }
    }
    
    /**
     * Extract line number from CompilerMessage
     */
    private int extractLineNumber(CompilerMessage message) {
        String text = message.getMessage();
        // Try to extract from message text like "Error:(42, 15)"
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("\\((\\d+),");
        java.util.regex.Matcher matcher = pattern.matcher(text);
        if (matcher.find()) {
            return Integer.parseInt(matcher.group(1));
        }
        return 0;
    }
    
    /**
     * Extract column number from CompilerMessage
     */
    private int extractColumnNumber(CompilerMessage message) {
        String text = message.getMessage();
        // Try to extract from message text like "Error:(42, 15)"
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile(", (\\d+)\\)");
        java.util.regex.Matcher matcher = pattern.matcher(text);
        if (matcher.find()) {
            return Integer.parseInt(matcher.group(1));
        }
        return 0;
    }
}