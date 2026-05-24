package com.kuai.project.ai.debug;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.command.WriteCommandAction;
import com.intellij.openapi.compiler.CompilerManager;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.PsiDocumentManager;
import com.intellij.psi.PsiFile;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Safely applies code fixes and verifies results
 */
public class FixApplicator {
    
    private final Project project;
    
    public FixApplicator(Project project) {
        this.project = project;
    }
    
    /**
     * Apply a fix to source code
     * @return true if successfully applied, false otherwise
     */
    public boolean applyFix(ErrorContext context, DebugSuggestion suggestion) {
        if (context.getDocument() == null || context.getPsiFile() == null) {
            return false;
        }
        
        Document document = context.getDocument();
        PsiFile psiFile = context.getPsiFile();
        String fixedCode = suggestion.getFixedCode();
        
        if (fixedCode == null || fixedCode.isEmpty()) {
            return false;
        }
        
        AtomicBoolean success = new AtomicBoolean(false);
        
        // Apply fix in write action
        ApplicationManager.getApplication().invokeLater(() -> {
            WriteCommandAction.runWriteCommandAction(project, "Apply Debug Fix", null, () -> {
                try {
                    // Replace entire document content with fixed code
                    document.setText(fixedCode);
                    
                    // Commit the document
                    PsiDocumentManager.getInstance(project).commitDocument(document);
                    
                    // Save the file
                    FileDocumentManager.getInstance().saveDocument(document);
                    
                    success.set(true);
                    suggestion.setApplied(true);
                    
                } catch (Exception e) {
                    System.err.println("Error applying fix: " + e.getMessage());
                    success.set(false);
                }
            });
        });
        
        // Wait a bit for the write action to complete
        try {
            Thread.sleep(500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        
        return success.get();
    }
    
    /**
     * Recompile the project to verify the fix
     */
    public VerificationResult recompileAndVerify(ErrorContext context, DebugSuggestion suggestion) {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<VerificationResult> resultRef = new AtomicReference<>();
        
        ApplicationManager.getApplication().invokeLater(() -> {
            try {
                CompilerManager compilerManager = CompilerManager.getInstance(project);
                
                // Get the virtual file
                VirtualFile file = context.getPsiFile() != null ? 
                    context.getPsiFile().getVirtualFile() : null;
                
                if (file != null) {
                    // Compile the specific file
                    compilerManager.compile(new VirtualFile[]{file}, (aborted, errors, warnings, compileContext) -> {
                        VerificationResult result = new VerificationResult();
                        
                        if (aborted) {
                            result.setSuccess(false);
                            result.setMessage("Compilation aborted");
                        } else if (errors > 0) {
                            result.setSuccess(false);
                            result.setMessage("Compilation failed with " + errors + " error(s)");
                            result.setErrorCount(errors);
                        } else {
                            result.setSuccess(true);
                            result.setMessage("✅ Compilation successful!");
                            result.setWarningCount(warnings);
                        }
                        
                        suggestion.setVerified(result.isSuccess());
                        suggestion.setVerificationResult(result.getMessage());
                        
                        resultRef.set(result);
                        latch.countDown();
                    });
                } else {
                    // Compile entire project if specific file not available
                    compilerManager.make((aborted, errors, warnings, compileContext) -> {
                        VerificationResult result = new VerificationResult();
                        
                        if (aborted) {
                            result.setSuccess(false);
                            result.setMessage("Compilation aborted");
                        } else if (errors > 0) {
                            result.setSuccess(false);
                            result.setMessage("Compilation failed with " + errors + " error(s)");
                            result.setErrorCount(errors);
                        } else {
                            result.setSuccess(true);
                            result.setMessage("✅ Compilation successful!");
                            result.setWarningCount(warnings);
                        }
                        
                        suggestion.setVerified(result.isSuccess());
                        suggestion.setVerificationResult(result.getMessage());
                        
                        resultRef.set(result);
                        latch.countDown();
                    });
                }
            } catch (Exception e) {
                VerificationResult result = new VerificationResult();
                result.setSuccess(false);
                result.setMessage("Error during compilation: " + e.getMessage());
                resultRef.set(result);
                latch.countDown();
            }
        });
        
        // Wait for compilation to complete (max 30 seconds)
        try {
            latch.await(30, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        
        VerificationResult result = resultRef.get();
        if (result == null) {
            result = new VerificationResult();
            result.setSuccess(false);
            result.setMessage("Compilation timeout");
        }
        
        return result;
    }
    
    /**
     * Create a backup point using IntelliJ's local history
     */
    public void createBackup(ErrorContext context) {
        // IntelliJ automatically creates local history on file changes
        // We can explicitly trigger it if needed
        if (context.getDocument() != null) {
            ApplicationManager.getApplication().invokeLater(() -> {
                FileDocumentManager.getInstance().saveDocument(context.getDocument());
            });
        }
    }
    
    /**
     * Rollback to previous version (uses IntelliJ's undo)
     */
    public boolean rollback(ErrorContext context) {
        // User can use Ctrl+Z to undo
        // For programmatic rollback, we'd need to store the previous content
        return false; // Placeholder - actual implementation would restore previous content
    }
    
    /**
     * Result of verification/compilation
     */
    public static class VerificationResult {
        private boolean success;
        private String message;
        private int errorCount;
        private int warningCount;
        
        public boolean isSuccess() { return success; }
        public void setSuccess(boolean success) { this.success = success; }
        
        public String getMessage() { return message; }
        public void setMessage(String message) { this.message = message; }
        
        public int getErrorCount() { return errorCount; }
        public void setErrorCount(int errorCount) { this.errorCount = errorCount; }
        
        public int getWarningCount() { return warningCount; }
        public void setWarningCount(int warningCount) { this.warningCount = warningCount; }
    }
}