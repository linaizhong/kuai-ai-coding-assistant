package com.kuai.project.ai.skills.debugging;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.project.Project;
import com.intellij.psi.*;
import com.intellij.psi.util.PsiTreeUtil;
import com.kuai.project.ai.skills.*;
import com.kuai.project.ai.services.llm.StreamController;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Java-backed performance debugging skill.
 *
 * Replaces the JSON-only "debug-performance" skill so that the "analysisTarget"
 * parameter actually reads code from the editor/PSI tree:
 *
 *   • Selected Code        → whatever text is highlighted in the editor
 *   • Current Method       → the PsiMethod that contains the cursor
 *   • Current Class        → the PsiClass that contains the cursor (full text)
 *   • Call Chain from Profiler → full file + user-supplied profiler data
 *
 * All other parameters (checkMemory, checkCPU, checkIO, checkAlgorithm,
 * optimizationLevel, showBenchmark) are preserved unchanged from the JSON
 * version and fed into the same prompt structure.
 */
public class PerformanceDebugSkill extends BaseSkill {

    private static final Logger LOG = Logger.getInstance(PerformanceDebugSkill.class);

    /** Must match the JSON skill id so SkillManager routes here instead of DynamicSkill. */
    public static final String SKILL_ID = "debug-performance";

    // ── analysisTarget option labels (must match JSON options exactly) ──────────
    private static final String TARGET_SELECTED   = "Selected Code";
    private static final String TARGET_METHOD     = "Current Method";
    private static final String TARGET_CLASS      = "Current Class";
    private static final String TARGET_PROFILER   = "Call Chain from Profiler";

    public PerformanceDebugSkill(Project project) {
        super(project,
            SKILL_ID,
            "Debug Performance Issues",
            "Identify and fix performance bottlenecks, memory leaks, and slow code. " +
            "Reads selected text, current method, or current class directly from the editor.",
            SkillCategory.DEBUGGING,
            "debug", "performance", "optimization", "slow", "memory", "profiling"
        );
    }

    // ── Parameters ──────────────────────────────────────────────────────────────

    @Override
    public List<SkillParameter> getRequiredParameters() {
        List<SkillParameter> params = new ArrayList<>();

        params.add(new SkillParameter.Builder()
            .name("analysisTarget")
            .displayName("Analysis Target")
            .type(SkillParameter.ParameterType.ENUM)
            .description("What to analyze — reads code directly from the editor for Method/Class options")
            .options(new String[]{
                TARGET_SELECTED,
                TARGET_METHOD,
                TARGET_CLASS,
                TARGET_PROFILER
            })
            .defaultValue(TARGET_SELECTED)
            .required(true)
            .build());

        params.add(new SkillParameter.Builder()
            .name("profilerData")
            .displayName("Profiler Data / Call Chain (optional)")
            .type(SkillParameter.ParameterType.TEXT)
            .description("Paste profiler output or call chain here — used when 'Call Chain from Profiler' is selected")
            .defaultValue("")
            .required(false)
            .build());

        params.add(new SkillParameter.Builder()
            .name("metrics")
            .displayName("Performance Metrics (optional)")
            .type(SkillParameter.ParameterType.TEXT)
            .description("Any known timing/memory metrics, e.g. 'method takes 800ms on 1k records'")
            .defaultValue("")
            .required(false)
            .build());

        params.add(new SkillParameter.Builder()
            .name("checkMemory")
            .displayName("Memory Analysis")
            .type(SkillParameter.ParameterType.BOOLEAN)
            .description("Check for memory leaks and excessive allocation")
            .defaultValue("true")
            .required(false)
            .build());

        params.add(new SkillParameter.Builder()
            .name("checkCPU")
            .displayName("CPU Analysis")
            .type(SkillParameter.ParameterType.BOOLEAN)
            .description("Check for CPU-intensive operations")
            .defaultValue("true")
            .required(false)
            .build());

        params.add(new SkillParameter.Builder()
            .name("checkIO")
            .displayName("I/O Analysis")
            .type(SkillParameter.ParameterType.BOOLEAN)
            .description("Check for inefficient I/O operations")
            .defaultValue("true")
            .required(false)
            .build());

        params.add(new SkillParameter.Builder()
            .name("checkAlgorithm")
            .displayName("Algorithm Complexity")
            .type(SkillParameter.ParameterType.BOOLEAN)
            .description("Analyse algorithm complexity (Big-O)")
            .defaultValue("true")
            .required(false)
            .build());

        params.add(new SkillParameter.Builder()
            .name("optimizationLevel")
            .displayName("Optimization Level")
            .type(SkillParameter.ParameterType.ENUM)
            .description("How aggressive should the optimisation be?")
            .options(new String[]{
                "Conservative (maintain readability)",
                "Balanced",
                "Aggressive (maximum performance)"
            })
            .defaultValue("Balanced")
            .required(true)
            .build());

        params.add(new SkillParameter.Builder()
            .name("showBenchmark")
            .displayName("Show Benchmark Code")
            .type(SkillParameter.ParameterType.BOOLEAN)
            .description("Include JMH/System.nanoTime benchmark code to measure the improvement")
            .defaultValue("false")
            .required(false)
            .build());

        return params;
    }

    // ── Applicability ────────────────────────────────────────────────────────────

    @Override
    public boolean isApplicable(SkillContext context) {
        // Always applicable — we handle the "nothing selected" case gracefully
        return true;
    }

    // ── Execution ────────────────────────────────────────────────────────────────

    @Override
    public CompletableFuture<SkillResult> execute(SkillContext context, StreamController controller) {

        String target          = context.getParameter("analysisTarget", TARGET_SELECTED);
        String profilerData    = context.getParameter("profilerData", "");
        String metrics         = context.getParameter("metrics", "");
        boolean checkMemory    = context.getParameter("checkMemory", true);
        boolean checkCPU       = context.getParameter("checkCPU", true);
        boolean checkIO        = context.getParameter("checkIO", true);
        boolean checkAlgorithm = context.getParameter("checkAlgorithm", true);
        String optLevel        = context.getParameter("optimizationLevel", "Balanced");
        boolean showBenchmark  = context.getParameter("showBenchmark", false);

        // Collect code on the EDT (PSI must be read on a read-action thread)
        CodeTarget codeTarget = collectCode(context, target, profilerData);

        if (codeTarget.code == null || codeTarget.code.isEmpty()) {
            return CompletableFuture.completedFuture(
                new SkillResult.Builder()
                    .text(buildNoCodeMessage(target))
                    .metadata("skill", SKILL_ID)
                    .metadata("success", false)
                    .build()
            );
        }

        String prompt = buildPrompt(codeTarget, target, metrics, profilerData,
                                    checkMemory, checkCPU, checkIO, checkAlgorithm,
                                    optLevel, showBenchmark);

        return executeLLM(prompt, controller)
            .thenApply(response -> buildResult(response, codeTarget, target));
    }

    // ── Code collection via PSI ──────────────────────────────────────────────────

    /**
     * Reads the appropriate code from the editor / PSI tree according to
     * the user's chosen analysisTarget.
     *
     * All PSI access is wrapped in a runReadAction so it is safe to call
     * from any thread.
     */
    private CodeTarget collectCode(SkillContext context, String target, String profilerData) {
        CodeTarget result = new CodeTarget();

        AtomicReference<String> codeRef     = new AtomicReference<>();
        AtomicReference<String> labelRef    = new AtomicReference<>();
        AtomicReference<String> languageRef = new AtomicReference<>();

        ApplicationManager.getApplication().runReadAction(() -> {
            PsiFile psiFile  = context.getPsiFile();
            Editor  editor   = context.getEditor();
            String  language = context.getLanguage() != null
                               ? context.getLanguage().toLowerCase() : "java";
            languageRef.set(language);

            switch (target) {

                // ── 1. Selected Code ───────────────────────────────────────
                case TARGET_SELECTED: {
                    String sel = context.getSelectedText();
                    if (sel != null && !sel.isEmpty()) {
                        codeRef.set(sel);
                        labelRef.set("selected code");
                    } else {
                        // Nothing selected — fall back to current file with a note
                        if (psiFile != null) {
                            codeRef.set(psiFile.getText());
                            labelRef.set("full file (no selection found — defaulted to file)");
                        }
                    }
                    break;
                }

                // ── 2. Current Method ──────────────────────────────────────
                case TARGET_METHOD: {
                    PsiMethod method = findMethodAtCaret(editor, psiFile);
                    if (method != null) {
                        codeRef.set(method.getText());
                        labelRef.set("method: " + method.getName()
                                     + (psiFile != null ? " in " + psiFile.getName() : ""));
                    } else if (psiFile != null) {
                        // Cursor not inside a method — fall back to file
                        codeRef.set(psiFile.getText());
                        labelRef.set("full file (cursor not inside a method — defaulted to file)");
                    }
                    break;
                }

                // ── 3. Current Class ──────────────────────────────────────
                case TARGET_CLASS: {
                    PsiClass psiClass = findClassAtCaret(editor, psiFile);
                    if (psiClass != null) {
                        codeRef.set(psiClass.getText());
                        labelRef.set("class: " + psiClass.getName()
                                     + (psiFile != null ? " in " + psiFile.getName() : ""));
                    } else if (psiFile != null) {
                        // Fall back to file text if no class found at caret
                        codeRef.set(psiFile.getText());
                        labelRef.set("full file (no class at caret — defaulted to file)");
                    }
                    break;
                }

                // ── 4. Call Chain from Profiler ───────────────────────────
                case TARGET_PROFILER: {
                    // Full file gives the AI maximum context to understand the call chain
                    if (psiFile != null) {
                        codeRef.set(psiFile.getText());
                        labelRef.set("full file + profiler data"
                                     + (psiFile != null ? " (" + psiFile.getName() + ")" : ""));
                    } else if (profilerData != null && !profilerData.isEmpty()) {
                        // No file open — just use profiler data; the AI can still help
                        codeRef.set("// No source file open. Analysis based on profiler data only.");
                        labelRef.set("profiler data only");
                    }
                    break;
                }

                default: {
                    if (psiFile != null) {
                        codeRef.set(psiFile.getText());
                        labelRef.set("full file");
                    }
                }
            }
        });

        result.code     = codeRef.get();
        result.label    = labelRef.get() != null ? labelRef.get() : "code";
        result.language = languageRef.get() != null ? languageRef.get() : "java";
        result.fileName = context.getPsiFile() != null
                          ? context.getPsiFile().getName() : "Unknown";

        return result;
    }

    /**
     * Find the PsiMethod that contains the caret position.
     * Returns null if the cursor is not inside a method body.
     */
    @Nullable
    private PsiMethod findMethodAtCaret(@Nullable Editor editor, @Nullable PsiFile psiFile) {
        if (editor == null || psiFile == null) return null;
        int offset = editor.getCaretModel().getOffset();
        PsiElement element = psiFile.findElementAt(offset);
        return PsiTreeUtil.getParentOfType(element, PsiMethod.class);
    }

    /**
     * Find the PsiClass that contains the caret position.
     * For nested classes this returns the innermost class.
     * Returns null if the cursor is not inside a class body.
     */
    @Nullable
    private PsiClass findClassAtCaret(@Nullable Editor editor, @Nullable PsiFile psiFile) {
        if (editor == null || psiFile == null) return null;
        int offset = editor.getCaretModel().getOffset();
        PsiElement element = psiFile.findElementAt(offset);
        return PsiTreeUtil.getParentOfType(element, PsiClass.class);
    }

    // ── Prompt building ──────────────────────────────────────────────────────────

    private String buildPrompt(CodeTarget codeTarget, String target,
                                String metrics, String profilerData,
                                boolean checkMemory, boolean checkCPU,
                                boolean checkIO, boolean checkAlgorithm,
                                String optLevel, boolean showBenchmark) {
        StringBuilder prompt = new StringBuilder();

        prompt.append("You are an expert Java performance engineer. ")
              .append("Analyze the following code for performance issues and provide ")
              .append("a complete, actionable optimization report.\n\n");

        // ── What was collected and how ──
        prompt.append("## SOURCE CONTEXT\n");
        prompt.append("Analysis target: **").append(target).append("**\n");
        prompt.append("Scope read: ").append(codeTarget.label).append("\n");
        prompt.append("File: ").append(codeTarget.fileName).append("\n");
        prompt.append("Language: ").append(codeTarget.language).append("\n");
        prompt.append("Optimization level: **").append(optLevel).append("**\n\n");

        // ── Code ──
        prompt.append("## CODE TO ANALYZE\n");
        prompt.append("```").append(codeTarget.language).append("\n");
        prompt.append(codeTarget.code).append("\n");
        prompt.append("```\n\n");

        // ── Optional profiler data ──
        if (profilerData != null && !profilerData.isEmpty()) {
            prompt.append("## PROFILER DATA / CALL CHAIN\n");
            prompt.append("```\n").append(profilerData).append("\n```\n\n");
        }

        // ── Optional metrics ──
        if (metrics != null && !metrics.isEmpty()) {
            prompt.append("## KNOWN PERFORMANCE METRICS\n");
            prompt.append(metrics).append("\n\n");
        }

        // ── Analysis focus ──
        prompt.append("## ANALYSIS FOCUS\n");
        if (checkMemory)    prompt.append("- Memory usage and leaks\n");
        if (checkCPU)       prompt.append("- CPU-intensive operations\n");
        if (checkIO)        prompt.append("- I/O operations and blocking calls\n");
        if (checkAlgorithm) prompt.append("- Algorithm complexity (Big-O)\n");
        prompt.append("\n");

        // ── Expected output format (mirrors original JSON template) ──
        prompt.append("---\n\n");
        prompt.append("Provide your analysis in this EXACT format:\n\n");

        prompt.append("## IDENTIFIED ISSUES\n");
        prompt.append("[List each performance issue with severity: CRITICAL / HIGH / MEDIUM / LOW]\n\n");

        prompt.append("## BOTTLENECK ANALYSIS\n");
        prompt.append("[Explain the root cause of the slowness, referencing specific lines or methods]\n\n");

        prompt.append("## OPTIMIZED CODE\n");
        prompt.append("```").append(codeTarget.language).append("\n");
        prompt.append("[Complete optimized version — never use '...' or truncate]\n");
        prompt.append("```\n\n");

        prompt.append("## PERFORMANCE IMPACT\n");
        prompt.append("- Before: [estimated performance / complexity]\n");
        prompt.append("- After: [estimated improvement]\n");
        prompt.append("- Big-O: [before → after]\n\n");

        prompt.append("## EXPLANATION\n");
        prompt.append("[Explain how each optimisation works and why it helps]\n\n");

        prompt.append("## TRADE-OFFS\n");
        prompt.append("[Note any trade-offs: readability, memory, thread-safety, etc.]\n\n");

        if (showBenchmark) {
            prompt.append("## BENCHMARK CODE\n");
            prompt.append("```").append(codeTarget.language).append("\n");
            prompt.append("[JMH or System.nanoTime benchmark to measure before/after]\n");
            prompt.append("```\n\n");
        }

        prompt.append("## PROFILING SUGGESTIONS\n");
        prompt.append("[Which IntelliJ profiler views / JVM flags / tools to use to verify the improvement]\n\n");

        prompt.append("## CONFIDENCE\n");
        prompt.append("[Rate your confidence: ⭐ to ⭐⭐⭐⭐⭐ — be honest if context is limited]\n");
        prompt.append("[Reasoning: brief explanation]\n\n");

        prompt.append("RULES:\n");
        prompt.append("1. Always provide COMPLETE, COMPILABLE code in the OPTIMIZED CODE section.\n");
        prompt.append("2. Never use '...' or ellipsis — provide full code.\n");
        prompt.append("3. Reference specific line numbers or method names where possible.\n");
        prompt.append("4. Match the optimization aggressiveness to the requested level: ")
              .append(optLevel).append(".\n");

        return prompt.toString();
    }

    // ── Result formatting ────────────────────────────────────────────────────────

    private SkillResult buildResult(String llmResponse, CodeTarget codeTarget, String target) {
        StringBuilder output = new StringBuilder();

        output.append("⚡ **Performance Debug Analysis**\n\n");
        output.append("**Analyzed:** ").append(codeTarget.label).append("\n");
        output.append("**Target type:** ").append(target).append("\n\n");
        output.append("---\n\n");
        output.append(llmResponse);

        return new SkillResult.Builder()
            .text(output.toString())
            .metadata("skill", SKILL_ID)
            .metadata("analysisTarget", target)
            .metadata("fileName", codeTarget.fileName)
            .metadata("success", true)
            .build();
    }

    /**
     * User-friendly message explaining what to do when no code could be collected.
     */
    private String buildNoCodeMessage(String target) {
        switch (target) {
            case TARGET_SELECTED:
                return "⚠️ **No code found.**\n\n" +
                       "Please select some code in the editor before running this skill with " +
                       "**Selected Code** mode.";
            case TARGET_METHOD:
                return "⚠️ **No method found at cursor.**\n\n" +
                       "Place your cursor inside a method body, then re-run the skill with " +
                       "**Current Method** mode.";
            case TARGET_CLASS:
                return "⚠️ **No class found at cursor.**\n\n" +
                       "Place your cursor inside a class body, then re-run the skill with " +
                       "**Current Class** mode.";
            case TARGET_PROFILER:
                return "⚠️ **No source file open and no profiler data provided.**\n\n" +
                       "Please open the relevant Java file in the editor **and/or** paste " +
                       "your profiler output into the *Profiler Data* field.";
            default:
                return "⚠️ **No code could be collected.** Please open a Java file in the editor.";
        }
    }

    // ── Internal data holder ─────────────────────────────────────────────────────

    /** Holds everything collected from the editor for a single execution. */
    private static class CodeTarget {
        String code;        // the actual source code text to send to the LLM
        String label;       // human-readable description of what was collected
        String language;    // e.g. "java", "kotlin"
        String fileName;    // e.g. "UserService.java"
    }
}