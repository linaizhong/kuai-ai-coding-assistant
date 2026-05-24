package com.kuai.project.ai.debug;

/**
 * Generates optimized LLM prompts for debugging based on ErrorContext
 */
public class DebugPromptGenerator {
    
    /**
     * Generate a comprehensive debug prompt from error context
     */
    public String generateDebugPrompt(ErrorContext context) {
        StringBuilder prompt = new StringBuilder();
        
        prompt.append("You are an expert Java debugging assistant. Analyze this error and provide a complete fix.\n\n");
        
        // Error Information
        prompt.append("## ERROR INFORMATION\n");
        prompt.append("Type: ").append(context.getErrorType().getDisplayName()).append("\n");
        prompt.append("Message: ").append(context.getErrorMessage()).append("\n");
        if (context.getFileName() != null) {
            prompt.append("Location: ").append(context.getFileName());
            if (context.getErrorLine() > 0) {
                prompt.append(":").append(context.getErrorLine());
            }
            prompt.append("\n");
        }
        prompt.append("\n");
        
        // Problematic Code
        if (context.getProblemCode() != null) {
            prompt.append("## PROBLEMATIC CODE\n");
            prompt.append("```java\n");
            prompt.append(context.getProblemCode()).append("\n");
            prompt.append("```\n\n");
        }
        
        // Surrounding Context
        if (context.getSurroundingCode() != null) {
            prompt.append("## SURROUNDING CONTEXT\n");
            prompt.append("```java\n");
            prompt.append(context.getSurroundingCode());
            prompt.append("```\n\n");
        }
        
        // Full Source Code (if no surrounding code available)
        if (context.getSurroundingCode() == null && context.getSourceCode() != null) {
            String sourceCode = context.getSourceCode();
            if (sourceCode.length() > 5000) {
                sourceCode = sourceCode.substring(0, 5000) + "\n... (truncated)";
            }
            prompt.append("## FULL SOURCE CODE\n");
            prompt.append("```java\n");
            prompt.append(sourceCode);
            prompt.append("\n```\n\n");
        }
        
        // Stack Trace
        if (context.getStackTrace() != null && !context.getStackTrace().isEmpty()) {
            prompt.append("## STACK TRACE\n");
            for (String line : context.getStackTrace()) {
                prompt.append(line).append("\n");
            }
            prompt.append("\n");
        }
        
        // Project Context
        prompt.append("## PROJECT CONTEXT\n");
        if (context.getProjectType() != null) {
            prompt.append("- Type: ").append(context.getProjectType()).append("\n");
        }
        if (context.getJavaVersion() != null) {
            prompt.append("- Java Version: ").append(context.getJavaVersion()).append("\n");
        }
        prompt.append("\n");
        
        // Test-specific information
        if (context.getErrorType() == ErrorContext.ErrorType.TEST_FAILURE) {
            if (context.getTestName() != null) {
                prompt.append("## TEST INFORMATION\n");
                prompt.append("Test: ").append(context.getTestName()).append("\n");
                if (context.getExpectedVsActual() != null) {
                    prompt.append("Expected vs Actual: ").append(context.getExpectedVsActual()).append("\n");
                }
                prompt.append("\n");
            }
        }
        
        // Instructions
        prompt.append("## YOUR TASK\n");
        prompt.append("Provide a complete debugging solution following this EXACT format:\n\n");
        
        prompt.append("## ROOT CAUSE\n");
        prompt.append("[Explain in 2-3 sentences what's causing this error and why it occurs]\n\n");
        
        prompt.append("## FIXED CODE\n");
        prompt.append("```java\n");
        prompt.append("[Provide the COMPLETE fixed code - either the full method or full file]\n");
        prompt.append("[Make sure the code is ready to copy-paste and replace the original]\n");
        prompt.append("[Include all necessary imports, method signatures, etc.]\n");
        prompt.append("```\n\n");
        
        prompt.append("## EXPLANATION\n");
        prompt.append("[Explain in 2-3 sentences how your fix resolves the issue]\n\n");
        
        prompt.append("## PREVENTION\n");
        prompt.append("- [Tip 1: How to avoid this error in the future]\n");
        prompt.append("- [Tip 2: Best practice related to this issue]\n");
        prompt.append("- [Tip 3: Code review point to watch for]\n\n");
        
        prompt.append("## CONFIDENCE\n");
        prompt.append("[Rate your confidence: ⭐ to ⭐⭐⭐⭐⭐]\n");
        prompt.append("[Reasoning: Brief explanation of rating]\n\n");
        
        prompt.append("IMPORTANT RULES:\n");
        prompt.append("1. Always provide COMPLETE, COMPILABLE code in FIXED CODE section\n");
        prompt.append("2. Never use \"...\" or ellipsis - provide full code\n");
        prompt.append("3. Ensure the fix follows Java best practices\n");
        prompt.append("4. Be honest in confidence rating if unsure\n");
        prompt.append("5. Make explanation clear for all skill levels\n");
        
        return prompt.toString();
    }
    
    /**
     * Generate alternative fix prompt after first fix failed
     */
    public String generateAlternativePrompt(ErrorContext context, DebugSuggestion previousAttempt) {
        StringBuilder prompt = new StringBuilder();
        
        prompt.append("The previous fix attempt did not resolve the error. Generate an ALTERNATIVE approach.\n\n");
        
        prompt.append("## ORIGINAL ERROR\n");
        prompt.append(context.getErrorMessage()).append("\n\n");
        
        prompt.append("## PREVIOUS FIX ATTEMPT\n");
        prompt.append("```java\n");
        prompt.append(previousAttempt.getFixedCode()).append("\n");
        prompt.append("```\n\n");
        
        prompt.append("## VERIFICATION RESULT\n");
        prompt.append(previousAttempt.getVerificationResult()).append("\n\n");
        
        prompt.append("Generate a DIFFERENT approach that:\n");
        prompt.append("1. Uses a completely different strategy\n");
        prompt.append("2. Addresses potential issues the first fix missed\n");
        prompt.append("3. Is more robust and comprehensive\n\n");
        
        // Reuse the main prompt structure
        prompt.append(generateDebugPrompt(context));
        
        return prompt.toString();
    }
    
    /**
     * Parse LLM response into DebugSuggestion
     */
    public DebugSuggestion parseResponse(String llmResponse, ErrorContext context) {
        DebugSuggestion suggestion = new DebugSuggestion();
        
        try {
            // Parse ROOT CAUSE
            String rootCause = extractSection(llmResponse, "## ROOT CAUSE", "## FIXED CODE");
            if (rootCause != null) {
                suggestion.setRootCauseExplanation(rootCause.trim());
            }
            
            // Parse FIXED CODE
            String fixedCode = extractCodeBlock(llmResponse, "## FIXED CODE");
            if (fixedCode != null) {
                suggestion.setFixedCode(fixedCode.trim());
                suggestion.setOriginalCode(context.getSourceCode());
            }
            
            // Parse EXPLANATION
            String explanation = extractSection(llmResponse, "## EXPLANATION", "## PREVENTION");
            if (explanation != null) {
                suggestion.setFixDescription(explanation.trim());
            }
            
            // Parse PREVENTION tips
            String prevention = extractSection(llmResponse, "## PREVENTION", "## CONFIDENCE");
            if (prevention != null) {
                String[] tips = prevention.split("\n");
                for (String tip : tips) {
                    tip = tip.trim();
                    if (tip.startsWith("-") || tip.startsWith("•")) {
                        suggestion.addPreventionTip(tip.substring(1).trim());
                    } else if (!tip.isEmpty()) {
                        suggestion.addPreventionTip(tip);
                    }
                }
            }
            
            // Parse CONFIDENCE
            String confidence = extractSection(llmResponse, "## CONFIDENCE", null);
            if (confidence != null) {
                int stars = countStars(confidence);
                suggestion.setConfidenceLevel(stars > 0 ? stars : 3); // Default to 3 if can't parse
            } else {
                suggestion.setConfidenceLevel(3); // Default confidence
            }
            
        } catch (Exception e) {
            System.err.println("Error parsing LLM response: " + e.getMessage());
            // Set defaults
            suggestion.setRootCauseExplanation("Failed to parse AI response");
            suggestion.setFixedCode("");
            suggestion.setFixDescription("Please review the raw response");
            suggestion.setConfidenceLevel(1);
        }
        
        return suggestion;
    }
    
    /**
     * Extract a section between two headers
     */
    private String extractSection(String text, String startMarker, String endMarker) {
        int startIdx = text.indexOf(startMarker);
        if (startIdx == -1) return null;
        
        startIdx += startMarker.length();
        
        int endIdx;
        if (endMarker != null) {
            endIdx = text.indexOf(endMarker, startIdx);
            if (endIdx == -1) {
                endIdx = text.length();
            }
        } else {
            endIdx = text.length();
        }
        
        return text.substring(startIdx, endIdx).trim();
    }
    
    /**
     * Extract code from a code block (```java ... ```)
     */
    private String extractCodeBlock(String text, String afterMarker) {
        int markerIdx = text.indexOf(afterMarker);
        if (markerIdx == -1) return null;
        
        int codeStart = text.indexOf("```", markerIdx);
        if (codeStart == -1) return null;
        
        // Skip the opening ``` and optional language specifier
        codeStart = text.indexOf("\n", codeStart) + 1;
        if (codeStart == 0) return null;
        
        int codeEnd = text.indexOf("```", codeStart);
        if (codeEnd == -1) return null;
        
        return text.substring(codeStart, codeEnd).trim();
    }
    
    /**
     * Count star emojis for confidence rating
     */
    private int countStars(String text) {
        int count = 0;
        for (char c : text.toCharArray()) {
            if (c == '⭐' || c == '★') {
                count++;
            }
        }
        return count;
    }
}