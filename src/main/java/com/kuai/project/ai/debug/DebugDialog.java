package com.kuai.project.ai.debug;

import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.DialogWrapper;
import com.intellij.ui.components.JBScrollPane;
import com.intellij.ui.components.JBTextArea;
import com.kuai.project.ai.services.llm.LLMService;
import com.kuai.project.ai.services.llm.LLMServiceFactory;
import org.jetbrains.annotations.Nullable;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.ActionEvent;

/**
 * Main dialog for debug automation
 * Shows error analysis, AI suggestions, and fix application
 */
public class DebugDialog extends DialogWrapper {
    
    private final Project project;
    private final ErrorContext errorContext;
    private final DebugSession debugSession;
    private final LLMServiceFactory serviceFactory;
    private final DebugPromptGenerator promptGenerator;
    private final FixApplicator fixApplicator;
    
    // UI Components
    private JPanel mainPanel;
    private JTextArea errorSummaryArea;
    private JTextArea analysisArea;
    private JTextArea fixCodeArea;
    private JLabel confidenceLabel;
    private JLabel statusLabel;
    private JButton analyzeButton;
    private JButton applyFixButton;
    private JButton tryAlternativeButton;
    private JButton copyFixButton;
    private JButton exportReportButton;
    private JProgressBar progressBar;
    
    // State
    private DebugSuggestion currentSuggestion;
    private boolean isAnalyzing = false;
    
    public DebugDialog(Project project, ErrorContext errorContext) {
        super(project, true);
        this.project = project;
        this.errorContext = errorContext;
        this.debugSession = new DebugSession(errorContext);
        this.serviceFactory = new LLMServiceFactory(project);
        this.promptGenerator = new DebugPromptGenerator();
        this.fixApplicator = new FixApplicator(project);
        
        setTitle("🐛 Debug Assistant - " + errorContext.getErrorType().getDisplayName());
        setModal(false); // Allow interaction with editor
        init();
        
        // Auto-start analysis if we have enough context
        if (errorContext.isComplete()) {
            SwingUtilities.invokeLater(this::analyzeError);
        }
    }
    
    @Nullable
    @Override
    protected JComponent createCenterPanel() {
        mainPanel = new JPanel(new BorderLayout(10, 10));
        mainPanel.setBorder(new EmptyBorder(10, 10, 10, 10));
        mainPanel.setPreferredSize(new Dimension(800, 600));
        
        // Top: Error Summary
        JPanel summaryPanel = createErrorSummaryPanel();
        
        // Center: Analysis and Fix
        JPanel analysisPanel = createAnalysisPanel();
        
        // Bottom: Actions
        JPanel actionsPanel = createActionsPanel();
        
        mainPanel.add(summaryPanel, BorderLayout.NORTH);
        mainPanel.add(analysisPanel, BorderLayout.CENTER);
        mainPanel.add(actionsPanel, BorderLayout.SOUTH);
        
        return mainPanel;
    }
    
    private JPanel createErrorSummaryPanel() {
        JPanel panel = new JPanel(new BorderLayout(5, 5));
        panel.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createTitledBorder("Error Summary"),
            new EmptyBorder(5, 5, 5, 5)
        ));
        
        errorSummaryArea = new JBTextArea();
        errorSummaryArea.setEditable(false);
        errorSummaryArea.setLineWrap(true);
        errorSummaryArea.setWrapStyleWord(true);
        errorSummaryArea.setRows(3);
        
        // Build error summary text
        StringBuilder summary = new StringBuilder();
        summary.append(errorContext.getErrorType().getIcon()).append(" ")
               .append(errorContext.getErrorType().getDisplayName()).append("\n");
        summary.append("Message: ").append(errorContext.getErrorMessage()).append("\n");
        if (errorContext.getErrorLocation() != null) {
            summary.append("Location: ").append(errorContext.getErrorLocation());
        }
        errorSummaryArea.setText(summary.toString());
        
        JBScrollPane scrollPane = new JBScrollPane(errorSummaryArea);
        panel.add(scrollPane, BorderLayout.CENTER);
        
        return panel;
    }
    
    private JPanel createAnalysisPanel() {
        JPanel panel = new JPanel(new BorderLayout(5, 5));
        
        // Tabbed pane for Analysis and Fix Code
        JTabbedPane tabbedPane = new JTabbedPane();
        
        // Tab 1: AI Analysis
        JPanel analysisTab = new JPanel(new BorderLayout());
        analysisTab.setBorder(new EmptyBorder(5, 5, 5, 5));
        
        analysisArea = new JBTextArea();
        analysisArea.setEditable(false);
        analysisArea.setLineWrap(true);
        analysisArea.setWrapStyleWord(true);
        analysisArea.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        analysisArea.setText("Click 'Analyze with AI' to get debugging suggestions...");
        
        JBScrollPane analysisScroll = new JBScrollPane(analysisArea);
        analysisTab.add(analysisScroll, BorderLayout.CENTER);
        
        // Tab 2: Fixed Code
        JPanel fixTab = new JPanel(new BorderLayout());
        fixTab.setBorder(new EmptyBorder(5, 5, 5, 5));
        
        fixCodeArea = new JBTextArea();
        fixCodeArea.setEditable(false);
        fixCodeArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
        fixCodeArea.setText("Fixed code will appear here after analysis...");
        
        JBScrollPane fixScroll = new JBScrollPane(fixCodeArea);
        fixTab.add(fixScroll, BorderLayout.CENTER);
        
        // Confidence indicator
        confidenceLabel = new JLabel("Confidence: N/A");
        confidenceLabel.setBorder(new EmptyBorder(5, 0, 0, 0));
        fixTab.add(confidenceLabel, BorderLayout.SOUTH);
        
        tabbedPane.addTab("📋 Analysis", analysisTab);
        tabbedPane.addTab("💻 Fixed Code", fixTab);
        
        panel.add(tabbedPane, BorderLayout.CENTER);
        
        return panel;
    }
    
    private JPanel createActionsPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(new EmptyBorder(10, 0, 0, 0));
        
        // Status and progress
        JPanel statusPanel = new JPanel(new BorderLayout(5, 5));
        
        statusLabel = new JLabel("Ready");
        statusLabel.setForeground(Color.GRAY);
        
        progressBar = new JProgressBar();
        progressBar.setIndeterminate(false);
        progressBar.setVisible(false);
        
        statusPanel.add(statusLabel, BorderLayout.NORTH);
        statusPanel.add(progressBar, BorderLayout.CENTER);
        
        // Action buttons
        JPanel buttonsPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        
        analyzeButton = new JButton("🔍 Analyze with AI");
        analyzeButton.addActionListener(e -> analyzeError());
        
        applyFixButton = new JButton("✅ Apply Fix");
        applyFixButton.setEnabled(false);
        applyFixButton.addActionListener(e -> applyFix());
        
        tryAlternativeButton = new JButton("🔄 Try Alternative");
        tryAlternativeButton.setEnabled(false);
        tryAlternativeButton.setVisible(false);
        tryAlternativeButton.addActionListener(e -> tryAlternative());
        
        copyFixButton = new JButton("📋 Copy Fix");
        copyFixButton.setEnabled(false);
        copyFixButton.addActionListener(e -> copyFix());
        
        exportReportButton = new JButton("📄 Export Report");
        exportReportButton.addActionListener(e -> exportReport());
        
        buttonsPanel.add(exportReportButton);
        buttonsPanel.add(copyFixButton);
        buttonsPanel.add(tryAlternativeButton);
        buttonsPanel.add(applyFixButton);
        buttonsPanel.add(analyzeButton);
        
        panel.add(statusPanel, BorderLayout.NORTH);
        panel.add(buttonsPanel, BorderLayout.SOUTH);
        
        return panel;
    }
    
    @Override
    protected Action[] createActions() {
        return new Action[]{
            new DialogWrapperAction("Close") {
                @Override
                protected void doAction(ActionEvent e) {
                    doCancelAction();
                }
            }
        };
    }
    
    /**
     * Analyze error with AI
     */
    private void analyzeError() {
        if (isAnalyzing) return;
        
        isAnalyzing = true;
        analyzeButton.setEnabled(false);
        applyFixButton.setEnabled(false);
        progressBar.setVisible(true);
        progressBar.setIndeterminate(true);
        setStatus("Analyzing error with AI...", Color.BLUE);
        
        // Generate prompt
        String prompt = debugSession.getAttempts().isEmpty() ?
            promptGenerator.generateDebugPrompt(errorContext) :
            promptGenerator.generateAlternativePrompt(errorContext, 
                debugSession.getLastAttempt().getSuggestion());
        
        // Call LLM
        LLMService llmService = serviceFactory.getCurrentService();
        LLMService.RequestConfig config = new LLMService.RequestConfig(llmService.getDefaultModel())
            .temperature(0.3)
            .maxTokens(4096);
        
        StringBuilder response = new StringBuilder();
        
        llmService.generateStream(
            prompt,
            config,
            // onChunk
            chunk -> SwingUtilities.invokeLater(() -> {
                response.append(chunk);
                updateAnalysisDisplay(response.toString());
            }),
            // onComplete
            () -> SwingUtilities.invokeLater(() -> {
                isAnalyzing = false;
                analyzeButton.setEnabled(true);
                progressBar.setVisible(false);
                
                // Parse response
                currentSuggestion = promptGenerator.parseResponse(response.toString(), errorContext);
                debugSession.addAttempt(currentSuggestion);
                
                // Update UI with parsed results
                displaySuggestion(currentSuggestion);
                
                applyFixButton.setEnabled(true);
                copyFixButton.setEnabled(true);
                setStatus("✅ Analysis complete! Review the fix and click 'Apply' when ready.", Color.GREEN);
            }),
            // onError
            error -> SwingUtilities.invokeLater(() -> {
                isAnalyzing = false;
                analyzeButton.setEnabled(true);
                progressBar.setVisible(false);
                setStatus("❌ Error: " + error, Color.RED);
                analysisArea.setText("Error analyzing with AI: " + error);
            })
        );
    }
    
    // Continued in part 2...
    
    private void updateAnalysisDisplay(String text) {
        analysisArea.setText(text);
        analysisArea.setCaretPosition(analysisArea.getDocument().getLength());
    }
    
    private void displaySuggestion(DebugSuggestion suggestion) {
        // Display root cause and explanation
        StringBuilder analysisText = new StringBuilder();
        analysisText.append("═══ ROOT CAUSE ═══\n\n");
        analysisText.append(suggestion.getRootCauseExplanation()).append("\n\n");
        analysisText.append("═══ EXPLANATION ═══\n\n");
        analysisText.append(suggestion.getFixDescription()).append("\n\n");
        
        if (!suggestion.getPreventionTips().isEmpty()) {
            analysisText.append("═══ PREVENTION TIPS ═══\n\n");
            for (String tip : suggestion.getPreventionTips()) {
                analysisText.append("• ").append(tip).append("\n");
            }
        }
        
        analysisArea.setText(analysisText.toString());
        
        // Display fixed code
        fixCodeArea.setText(suggestion.getFixedCode());
        
        // Display confidence
        confidenceLabel.setText("Confidence: " + suggestion.getConfidenceStars() + 
                               " (" + suggestion.getConfidenceText() + ")");
    }
    
    private void applyFix() {
        if (currentSuggestion == null) return;
        
        int confirm = JOptionPane.showConfirmDialog(mainPanel,
            "Apply this fix to your code?\n\n" +
            "The original code will be replaced.\n" +
            "You can undo using Ctrl+Z if needed.",
            "Confirm Fix Application",
            JOptionPane.YES_NO_OPTION,
            JOptionPane.QUESTION_MESSAGE);
        
        if (confirm != JOptionPane.YES_OPTION) return;
        
        setStatus("Applying fix...", Color.BLUE);
        applyFixButton.setEnabled(false);
        
        // Apply the fix
        boolean applied = fixApplicator.applyFix(errorContext, currentSuggestion);
        
        if (applied) {
            debugSession.getLastAttempt().setApplied(true);
            setStatus("Fix applied. Recompiling...", Color.BLUE);
            
            // Verify the fix
            SwingUtilities.invokeLater(() -> verifyFix());
        } else {
            setStatus("❌ Failed to apply fix", Color.RED);
            applyFixButton.setEnabled(true);
        }
    }
    
    private void verifyFix() {
        FixApplicator.VerificationResult result = fixApplicator.recompileAndVerify(errorContext, currentSuggestion);
        
        debugSession.getLastAttempt().setVerified(result.isSuccess());
        debugSession.getLastAttempt().setVerificationResult(result.getMessage());
        
        if (result.isSuccess()) {
            debugSession.markResolved();
            setStatus("✅ " + result.getMessage(), Color.GREEN);
            JOptionPane.showMessageDialog(mainPanel,
                "Fix successfully applied and verified!\n" +
                "The error has been resolved.",
                "Success",
                JOptionPane.INFORMATION_MESSAGE);
            dispose();
        } else {
            setStatus("❌ Fix didn't resolve the error", Color.RED);
            
            if (!debugSession.hasReachedMaxAttempts()) {
                tryAlternativeButton.setVisible(true);
                tryAlternativeButton.setEnabled(true);
                
                int retry = JOptionPane.showConfirmDialog(mainPanel,
                    "The fix didn't resolve the error:\n" +
                    result.getMessage() + "\n\n" +
                    "Would you like to try an alternative approach?",
                    "Fix Failed",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.WARNING_MESSAGE);
                
                if (retry == JOptionPane.YES_OPTION) {
                    tryAlternative();
                }
            } else {
                JOptionPane.showMessageDialog(mainPanel,
                    "Maximum attempts reached (" + debugSession.getMaxAttempts() + ").\n" +
                    "Please review the suggestions manually or try a different approach.",
                    "Max Attempts",
                    JOptionPane.WARNING_MESSAGE);
            }
        }
    }
    
    private void tryAlternative() {
        tryAlternativeButton.setEnabled(false);
        analyzeError();
    }
    
    private void copyFix() {
        if (currentSuggestion != null && currentSuggestion.getFixedCode() != null) {
            java.awt.datatransfer.StringSelection selection = 
                new java.awt.datatransfer.StringSelection(currentSuggestion.getFixedCode());
            java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().setContents(selection, selection);
            setStatus("✅ Fix copied to clipboard", Color.GREEN);
        }
    }
    
    private void exportReport() {
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle("Export Debug Report");
        fileChooser.setSelectedFile(new java.io.File("debug_report_" + 
            System.currentTimeMillis() + ".md"));
        
        if (fileChooser.showSaveDialog(mainPanel) == JFileChooser.APPROVE_OPTION) {
            try {
                String report = debugSession.exportReport();
                java.nio.file.Files.write(
                    fileChooser.getSelectedFile().toPath(),
                    report.getBytes()
                );
                setStatus("✅ Report exported successfully", Color.GREEN);
                JOptionPane.showMessageDialog(mainPanel,
                    "Debug report exported to:\n" + fileChooser.getSelectedFile().getAbsolutePath(),
                    "Success",
                    JOptionPane.INFORMATION_MESSAGE);
            } catch (Exception ex) {
                setStatus("❌ Failed to export report", Color.RED);
                JOptionPane.showMessageDialog(mainPanel,
                    "Error exporting report: " + ex.getMessage(),
                    "Error",
                    JOptionPane.ERROR_MESSAGE);
            }
        }
    }
    
    private void setStatus(String message, Color color) {
        statusLabel.setText(message);
        statusLabel.setForeground(color);
    }
}