package com.kuai.project.ai.skills.external;

import com.intellij.openapi.project.Project;
import com.kuai.project.ai.skills.*;
import com.kuai.project.ai.services.llm.StreamController;
import java.util.concurrent.CompletableFuture;

public abstract class ExternalAction extends BaseSkill {
    
    protected final ExternalActionManager actionManager;
    protected final CommandExecutor commandExecutor;
    
    public ExternalAction(Project project, String id, String name, String description,
                          SkillCategory category, String... tags) {
        super(project, id, name, description, category, tags);
        this.actionManager = new ExternalActionManager(project);
        this.commandExecutor = new CommandExecutor();
    }
    
    protected CompletableFuture<ProcessOutput> executeCommand(String... command) {
        return commandExecutor.execute(command);
    }
    
    protected CompletableFuture<ProcessOutput> executeCommand(String[] command, String workingDir) {
        return commandExecutor.execute(command, workingDir);
    }
    
    protected boolean isCommandAvailable(String command) {
        return commandExecutor.isCommandAvailable(command);
    }
}