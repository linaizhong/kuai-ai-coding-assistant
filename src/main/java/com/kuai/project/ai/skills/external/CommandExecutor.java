package com.kuai.project.ai.skills.external;

import com.intellij.openapi.diagnostic.Logger;
import java.io.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

public class CommandExecutor {
    private static final Logger LOG = Logger.getInstance(CommandExecutor.class);
    private static final int TIMEOUT_SECONDS = 60;
    
    public CompletableFuture<ProcessOutput> execute(String... command) {
        return execute(command, null);
    }
    
    public CompletableFuture<ProcessOutput> execute(String[] command, String workingDir) {
        CompletableFuture<ProcessOutput> future = new CompletableFuture<>();
        
        try {
            ProcessBuilder pb = new ProcessBuilder(command);
            if (workingDir != null) {
                pb.directory(new File(workingDir));
            }
            pb.redirectErrorStream(true);
            
            LOG.info("Executing command: " + String.join(" ", command));
            Process process = pb.start();
            
            StringBuilder output = new StringBuilder();
            StringBuilder error = new StringBuilder();
            
            Thread outputReader = new Thread(() -> {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(process.getInputStream()))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        output.append(line).append("\n");
                        LOG.debug("Output: " + line);
                    }
                } catch (IOException e) {
                    LOG.error("Error reading output", e);
                }
            });
            
            Thread errorReader = new Thread(() -> {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(process.getErrorStream()))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        error.append(line).append("\n");
                        LOG.debug("Error: " + line);
                    }
                } catch (IOException e) {
                    LOG.error("Error reading error stream", e);
                }
            });
            
            outputReader.start();
            errorReader.start();
            
            boolean completed = process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            
            outputReader.join(1000);
            errorReader.join(1000);
            
            if (!completed) {
                process.destroyForcibly();
                future.completeExceptionally(new RuntimeException("Command timed out after " + TIMEOUT_SECONDS + " seconds"));
            } else {
                future.complete(new ProcessOutput(process.exitValue(), output.toString(), error.toString()));
            }
            
        } catch (Exception e) {
            LOG.error("Command execution failed", e);
            future.completeExceptionally(e);
        }
        
        return future;
    }
    
    public boolean isCommandAvailable(String command) {
        try {
            String[] checkCmd;
            String os = System.getProperty("os.name").toLowerCase();
            if (os.contains("windows")) {
                checkCmd = new String[]{"where", command};
            } else {
                checkCmd = new String[]{"which", command};
            }
            
            Process process = Runtime.getRuntime().exec(checkCmd);
            boolean completed = process.waitFor(5, TimeUnit.SECONDS);
            return completed && process.exitValue() == 0;
        } catch (Exception e) {
            return false;
        }
    }
}