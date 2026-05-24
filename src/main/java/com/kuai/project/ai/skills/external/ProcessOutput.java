package com.kuai.project.ai.skills.external;

public class ProcessOutput {
    private final int exitCode;
    private final String stdout;
    private final String stderr;
    
    public ProcessOutput(int exitCode, String stdout, String stderr) {
        this.exitCode = exitCode;
        this.stdout = stdout;
        this.stderr = stderr;
    }
    
    public int getExitCode() { return exitCode; }
    public String getStdout() { return stdout; }
    public String getStderr() { return stderr; }
    public boolean isSuccess() { return exitCode == 0; }
    
    public String getOutput() {
        StringBuilder sb = new StringBuilder();
        if (!stdout.isEmpty()) {
            sb.append(stdout);
        }
        if (!stderr.isEmpty()) {
            if (sb.length() > 0) sb.append("\n");
            sb.append("Errors:\n").append(stderr);
        }
        return sb.toString();
    }
}