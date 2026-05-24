package com.kuai.project.ai.skills.external.complex;

import com.intellij.openapi.project.Project;
import com.kuai.project.ai.skills.*;
import com.kuai.project.ai.skills.external.CommandExecutor;
import com.kuai.project.ai.skills.external.ExternalActionManager;
import com.kuai.project.ai.skills.external.ProcessOutput;
import com.kuai.project.ai.services.llm.StreamController;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Complex multi-step deployment skill
 */
public class FullStackDeploySkill extends BaseSkill {
    
    private final CommandExecutor executor;
    private final ExternalActionManager toolManager;
    private final StringBuilder deploymentLog;
    private boolean deploymentSuccessful;
    private String dockerImageName;
    
    public FullStackDeploySkill(Project project) {
        super(project,
            "fullstack-deploy",
            "Full Stack Deployment",
            "Complete deployment pipeline: Git → Build → Docker → Push → Deploy",
            SkillCategory.CODE_GENERATION,
            "devops", "deployment", "ci/cd", "docker", "kubernetes");
        
        this.executor = new CommandExecutor();
        this.toolManager = new ExternalActionManager(project);
        this.deploymentLog = new StringBuilder();
        this.deploymentSuccessful = false;
    }
    
    @Override
    public List<SkillParameter> getRequiredParameters() {
        List<SkillParameter> params = new ArrayList<>();
        
        // Basic project info
        params.add(new SkillParameter.Builder()
            .name("projectName")
            .displayName("Project Name")
            .type(SkillParameter.ParameterType.STRING)
            .description("Name of your project/application")
            .defaultValue("myapp")
            .required(true)
            .build());
            
        params.add(new SkillParameter.Builder()
            .name("version")
            .displayName("Version Tag")
            .type(SkillParameter.ParameterType.STRING)
            .description("Version number for this deployment")
            .defaultValue("1.0.0")
            .required(true)
            .build());
            
        params.add(new SkillParameter.Builder()
            .name("commitMessage")
            .displayName("Git Commit Message")
            .type(SkillParameter.ParameterType.TEXT)
            .description("Message for git commit")
            .defaultValue("Automated deployment")
            .required(true)
            .build());
        
        // Build configuration
        params.add(new SkillParameter.Builder()
            .name("buildTool")
            .displayName("Build Tool")
            .type(SkillParameter.ParameterType.ENUM)
            .description("Which build tool to use")
            .options(new String[]{"maven", "gradle", "npm"})
            .defaultValue("maven")
            .required(true)
            .build());
        
        // Docker registry settings
        params.add(new SkillParameter.Builder()
            .name("dockerRegistry")
            .displayName("Docker Registry")
            .type(SkillParameter.ParameterType.ENUM)
            .description("Where to push the Docker image")
            .options(new String[]{"Docker Hub", "GitHub Container Registry", "AWS ECR", "Private Registry"})
            .defaultValue("Docker Hub")
            .required(true)
            .build());
            
        params.add(new SkillParameter.Builder()
            .name("registryUrl")
            .displayName("Registry URL")
            .type(SkillParameter.ParameterType.STRING)
            .description("Full registry URL")
            .defaultValue("docker.io")
            .required(true)
            .build());
            
        params.add(new SkillParameter.Builder()
            .name("registryUsername")
            .displayName("Registry Username")
            .type(SkillParameter.ParameterType.STRING)
            .description("Username for registry authentication")
            .defaultValue("")
            .required(true)
            .build());
            
        params.add(new SkillParameter.Builder()
            .name("registryPassword")
            .displayName("Registry Password/Token")
            .type(SkillParameter.ParameterType.STRING)
            .description("Password or access token")
            .defaultValue("")
            .required(true)
            .build());
        
        // Deployment target
        params.add(new SkillParameter.Builder()
            .name("deployTarget")
            .displayName("Deployment Target")
            .type(SkillParameter.ParameterType.ENUM)
            .description("Where to deploy the application")
            .options(new String[]{"Local Docker", "SSH Server", "Kubernetes", "Docker Swarm", "None (build only)"})
            .defaultValue("Local Docker")
            .required(true)
            .build());
            
        // SSH parameters (conditionally required)
        params.add(new SkillParameter.Builder()
            .name("sshHost")
            .displayName("SSH Host")
            .type(SkillParameter.ParameterType.STRING)
            .description("SSH server address (for SSH deployment)")
            .defaultValue("")
            .required(false)
            .build());
            
        params.add(new SkillParameter.Builder()
            .name("sshUser")
            .displayName("SSH User")
            .type(SkillParameter.ParameterType.STRING)
            .description("SSH username")
            .defaultValue("")
            .required(false)
            .build());
            
        params.add(new SkillParameter.Builder()
            .name("sshKeyPath")
            .displayName("SSH Key Path")
            .type(SkillParameter.ParameterType.FILE_PATH)
            .description("Path to SSH private key")
            .defaultValue("~/.ssh/id_rsa")
            .required(false)
            .build());
        
        // Kubernetes parameters
        params.add(new SkillParameter.Builder()
            .name("kubeConfig")
            .displayName("KubeConfig Path")
            .type(SkillParameter.ParameterType.FILE_PATH)
            .description("Path to Kubernetes config file")
            .defaultValue("~/.kube/config")
            .required(false)
            .build());
            
        params.add(new SkillParameter.Builder()
            .name("namespace")
            .displayName("Kubernetes Namespace")
            .type(SkillParameter.ParameterType.STRING)
            .description("Kubernetes namespace")
            .defaultValue("default")
            .required(false)
            .build());
            
        params.add(new SkillParameter.Builder()
            .name("deploymentName")
            .displayName("Deployment Name")
            .type(SkillParameter.ParameterType.STRING)
            .description("Kubernetes deployment name")
            .defaultValue("myapp-deployment")
            .required(false)
            .build());
        
        // Port configuration
        params.add(new SkillParameter.Builder()
                .name("containerPort")
                .displayName("Container Port")
                .type(SkillParameter.ParameterType.NUMBER)
                .description("Port the application listens on")
                .defaultValue("8080")     // Must be a valid number string
                .required(true)
                .build());

        params.add(new SkillParameter.Builder()
                .name("hostPort")
                .displayName("Host Port")
                .type(SkillParameter.ParameterType.NUMBER)
                .description("Port to expose on host (for local Docker)")
                .defaultValue("80")        // Must be a valid number string
                .required(false)
                .build());

        // Options
        params.add(new SkillParameter.Builder()
            .name("runTests")
            .displayName("Run Tests")
            .type(SkillParameter.ParameterType.BOOLEAN)
            .description("Run tests before building")
            .defaultValue("true")
            .required(false)
            .build());
            
        params.add(new SkillParameter.Builder()
            .name("skipPush")
            .displayName("Skip Docker Push")
            .type(SkillParameter.ParameterType.BOOLEAN)
            .description("Build Docker image but don't push")
            .defaultValue("false")
            .required(false)
            .build());
            
        params.add(new SkillParameter.Builder()
            .name("cleanup")
            .displayName("Cleanup After Deploy")
            .type(SkillParameter.ParameterType.BOOLEAN)
            .description("Remove old containers/images after successful deploy")
            .defaultValue("true")
            .required(false)
            .build());
        
        return params;
    }
    
    @Override
    public boolean isApplicable(SkillContext context) {
        // Check if required tools are available
        return toolManager.isToolAvailable("git") &&
               (toolManager.isToolAvailable("mvn") || 
                toolManager.isToolAvailable("gradle") || 
                toolManager.isToolAvailable("npm"));
    }
    
    @Override
    public CompletableFuture<SkillResult> execute(SkillContext context, StreamController controller) {
        deploymentLog.setLength(0);
        deploymentSuccessful = true;
        
        String projectName = context.getParameter("projectName", "myapp");
        String version = context.getParameter("version", "1.0.0");
        dockerImageName = projectName + ":" + version;
        
        String workingDir = project.getBasePath();
        
        return CompletableFuture.supplyAsync(() -> {
            // Step 1: Git commit and push
            log("📦 Step 1: Git Operations");
            if (!executeGitCommands(context, workingDir)) {
                return createFailureResult("Git operations failed");
            }
            
            // Step 2: Run tests (optional)
            boolean runTests = context.getParameter("runTests", true);
            if (runTests) {
                log("\n🧪 Step 2: Running Tests");
                if (!executeTests(context, workingDir)) {
                    return createFailureResult("Tests failed");
                }
            } else {
                log("\n⏭️ Step 2: Skipping tests");
            }
            
            // Step 3: Build application
            log("\n🔨 Step 3: Building Application");
            if (!executeBuild(context, workingDir)) {
                return createFailureResult("Build failed");
            }
            
            // Step 4: Build Docker image
            log("\n🐳 Step 4: Building Docker Image");
            if (!buildDockerImage(context, workingDir)) {
                return createFailureResult("Docker build failed");
            }
            
            // Step 5: Push to registry (unless skipped)
            boolean skipPush = context.getParameter("skipPush", false);
            if (!skipPush) {
                log("\n📤 Step 5: Pushing to Registry");
                if (!pushToRegistry(context)) {
                    return createFailureResult("Registry push failed");
                }
            } else {
                log("\n⏭️ Step 5: Skipping registry push");
            }
            
            // Step 6: Deploy
            String deployTarget = context.getParameter("deployTarget", "Local Docker");
            if (!"None (build only)".equals(deployTarget)) {
                log("\n🚀 Step 6: Deploying to " + deployTarget);
                if (!deployApplication(context, deployTarget)) {
                    return createFailureResult("Deployment failed");
                }
            }
            
            // Step 7: Cleanup
            boolean cleanup = context.getParameter("cleanup", true);
            if (cleanup && deploymentSuccessful) {
                log("\n🧹 Step 7: Cleaning up");
                performCleanup(context);
            }
            
            // Final success message
            log("\n✅ **DEPLOYMENT COMPLETE**");
            log("Application: " + projectName);
            log("Version: " + version);
            log("Docker Image: " + dockerImageName);
            log("Deployed to: " + deployTarget);
            
            return new SkillResult.Builder()
                .text(deploymentLog.toString())
                .metadata("success", true)
                .metadata("imageName", dockerImageName)
                .build();
        });
    }
    
    private boolean executeGitCommands(SkillContext context, String workingDir) {
        String commitMessage = context.getParameter("commitMessage", "Automated deployment");
        
        // Check if there are changes to commit
        ProcessOutput statusOutput = executeCommand(new String[]{"git", "status", "--porcelain"}, workingDir);
        if (statusOutput != null && !statusOutput.getStdout().isEmpty()) {
            // Changes exist, commit them
            log("📝 Committing changes...");
            
            ProcessOutput addOutput = executeCommand(new String[]{"git", "add", "."}, workingDir);
            if (addOutput == null || !addOutput.isSuccess()) {
                log("❌ Failed to add files: " + (addOutput != null ? addOutput.getStderr() : "Unknown error"));
                return false;
            }
            
            ProcessOutput commitOutput = executeCommand(new String[]{"git", "commit", "-m", commitMessage}, workingDir);
            if (commitOutput == null || !commitOutput.isSuccess()) {
                log("⚠️ Nothing to commit or commit failed: " + 
                    (commitOutput != null ? commitOutput.getStderr() : "Unknown error"));
            } else {
                log("✅ Changes committed");
            }
        } else {
            log("✅ No changes to commit");
        }
        
        // Push to remote
        log("📤 Pushing to remote...");
        ProcessOutput pushOutput = executeCommand(new String[]{"git", "push"}, workingDir);
        if (pushOutput != null && pushOutput.isSuccess()) {
            log("✅ Push successful");
            return true;
        } else {
            log("⚠️ Push failed: " + (pushOutput != null ? pushOutput.getStderr() : "Unknown error"));
            // Non-fatal, continue anyway
            return true;
        }
    }
    
    private boolean executeTests(SkillContext context, String workingDir) {
        String buildTool = context.getParameter("buildTool", "maven");
        String[] testCommand;
        
        switch (buildTool) {
            case "maven":
                testCommand = new String[]{"mvn", "test"};
                break;
            case "gradle":
                testCommand = new String[]{"gradle", "test"};
                break;
            case "npm":
                testCommand = new String[]{"npm", "test"};
                break;
            default:
                log("❌ Unknown build tool: " + buildTool);
                return false;
        }
        
        ProcessOutput output = executeCommand(testCommand, workingDir);
        if (output != null && output.isSuccess()) {
            log("✅ All tests passed");
            return true;
        } else {
            log("❌ Tests failed:\n" + (output != null ? output.getStderr() : "Unknown error"));
            return false;
        }
    }
    
    private boolean executeBuild(SkillContext context, String workingDir) {
        String buildTool = context.getParameter("buildTool", "maven");
        String[] buildCommand;
        
        switch (buildTool) {
            case "maven":
                buildCommand = new String[]{"mvn", "clean", "package", "-DskipTests"};
                break;
            case "gradle":
                buildCommand = new String[]{"gradle", "clean", "build", "-x", "test"};
                break;
            case "npm":
                buildCommand = new String[]{"npm", "run", "build"};
                break;
            default:
                log("❌ Unknown build tool: " + buildTool);
                return false;
        }
        
        ProcessOutput output = executeCommand(buildCommand, workingDir);
        if (output != null && output.isSuccess()) {
            log("✅ Build successful");
            return true;
        } else {
            log("❌ Build failed:\n" + (output != null ? output.getStderr() : "Unknown error"));
            return false;
        }
    }
    
    private boolean buildDockerImage(SkillContext context, String workingDir) {
        String projectName = context.getParameter("projectName", "myapp");
        String version = context.getParameter("version", "1.0.0");
        int containerPort = context.getParameter("containerPort", 8080);
        
        // Create Dockerfile if it doesn't exist
        createDockerfileIfNeeded(workingDir, context);
        
        // Build the image
        String imageName = projectName + ":" + version;
        log("🔨 Building image: " + imageName);
        
        ProcessOutput buildOutput = executeCommand(
            new String[]{"docker", "build", "-t", imageName, "."}, 
            workingDir
        );
        
        if (buildOutput != null && buildOutput.isSuccess()) {
            log("✅ Docker image built successfully");
            
            // Also tag as latest
            executeCommand(new String[]{"docker", "tag", imageName, projectName + ":latest"}, workingDir);
            
            return true;
        } else {
            log("❌ Docker build failed:\n" + (buildOutput != null ? buildOutput.getStderr() : "Unknown error"));
            return false;
        }
    }
    
    private void createDockerfileIfNeeded(String workingDir, SkillContext context) {
        File dockerfile = new File(workingDir, "Dockerfile");
        if (dockerfile.exists()) {
            log("📋 Using existing Dockerfile");
            return;
        }
        
        String buildTool = context.getParameter("buildTool", "maven");
        int containerPort = context.getParameter("containerPort", 8080);
        
        StringBuilder content = new StringBuilder();
        content.append("# Generated by Kuai AI Deployment\n");
        
        switch (buildTool) {
            case "maven":
                content.append("FROM maven:3.8-openjdk-11 AS builder\n");
                content.append("WORKDIR /app\n");
                content.append("COPY pom.xml .\n");
                content.append("RUN mvn dependency:go-offline\n");
                content.append("COPY src ./src\n");
                content.append("RUN mvn package -DskipTests\n\n");
                content.append("FROM openjdk:11-jre-slim\n");
                content.append("WORKDIR /app\n");
                content.append("COPY --from=builder /app/target/*.jar app.jar\n");
                content.append("EXPOSE ").append(containerPort).append("\n");
                content.append("ENTRYPOINT [\"java\", \"-jar\", \"app.jar\"]\n");
                break;
                
            case "gradle":
                content.append("FROM gradle:7-jdk11 AS builder\n");
                content.append("WORKDIR /app\n");
                content.append("COPY build.gradle settings.gradle ./\n");
                content.append("RUN gradle dependencies --no-daemon\n");
                content.append("COPY src ./src\n");
                content.append("RUN gradle build -x test --no-daemon\n\n");
                content.append("FROM openjdk:11-jre-slim\n");
                content.append("WORKDIR /app\n");
                content.append("COPY --from=builder /app/build/libs/*.jar app.jar\n");
                content.append("EXPOSE ").append(containerPort).append("\n");
                content.append("ENTRYPOINT [\"java\", \"-jar\", \"app.jar\"]\n");
                break;
                
            case "npm":
                content.append("FROM node:16-alpine AS builder\n");
                content.append("WORKDIR /app\n");
                content.append("COPY package*.json ./\n");
                content.append("RUN npm ci\n");
                content.append("COPY . .\n");
                content.append("RUN npm run build\n\n");
                content.append("FROM nginx:alpine\n");
                content.append("COPY --from=builder /app/build /usr/share/nginx/html\n");
                content.append("EXPOSE 80\n");
                break;
        }
        
        try {
            java.nio.file.Files.writeString(dockerfile.toPath(), content.toString());
            log("📝 Created Dockerfile for " + buildTool + " application");
        } catch (Exception e) {
            log("⚠️ Failed to create Dockerfile: " + e.getMessage());
        }
    }
    
    private boolean pushToRegistry(SkillContext context) {
        String registry = context.getParameter("registryUrl", "docker.io");
        String username = context.getParameter("registryUsername", "");
        String password = context.getParameter("registryPassword", "");
        String projectName = context.getParameter("projectName", "myapp");
        String version = context.getParameter("version", "1.0.0");
        
        // Login to registry if credentials provided
        if (!username.isEmpty() && !password.isEmpty()) {
            log("🔐 Logging into " + registry);
            
            // Use echo to pipe password to docker login (safer than command line arg)
            String[] loginCommand = {
                "sh", "-c", 
                "echo '" + password + "' | docker login " + registry + " -u " + username + " --password-stdin"
            };
            
            ProcessOutput loginOutput = executeCommand(loginCommand, null);
            if (loginOutput == null || !loginOutput.isSuccess()) {
                log("❌ Registry login failed");
                return false;
            }
            log("✅ Login successful");
        }
        
        // Tag for registry
        String localImage = projectName + ":" + version;
        String remoteImage = registry + "/" + username + "/" + projectName + ":" + version;
        
        log("🏷️ Tagging image: " + remoteImage);
        ProcessOutput tagOutput = executeCommand(new String[]{"docker", "tag", localImage, remoteImage}, null);
        if (tagOutput == null || !tagOutput.isSuccess()) {
            log("❌ Tagging failed");
            return false;
        }
        
        // Push image
        log("📤 Pushing image...");
        ProcessOutput pushOutput = executeCommand(new String[]{"docker", "push", remoteImage}, null);
        if (pushOutput != null && pushOutput.isSuccess()) {
            log("✅ Push successful");
            
            // Also push latest tag
            String latestImage = registry + "/" + username + "/" + projectName + ":latest";
            executeCommand(new String[]{"docker", "tag", localImage, latestImage}, null);
            executeCommand(new String[]{"docker", "push", latestImage}, null);
            
            dockerImageName = remoteImage;
            return true;
        } else {
            log("❌ Push failed:\n" + (pushOutput != null ? pushOutput.getStderr() : "Unknown error"));
            return false;
        }
    }
    
    private boolean deployApplication(SkillContext context, String target) {
        String projectName = context.getParameter("projectName", "myapp");
        String version = context.getParameter("version", "1.0.0");
        int hostPort = context.getParameter("hostPort", 80);
        int containerPort = context.getParameter("containerPort", 8080);
        
        switch (target) {
            case "Local Docker":
                return deployToLocalDocker(projectName, version, hostPort, containerPort);
                
            case "SSH Server":
                return deployViaSSH(context);
                
            case "Kubernetes":
                return deployToKubernetes(context);
                
            case "Docker Swarm":
                return deployToSwarm(context);
                
            default:
                log("⚠️ Unknown deployment target: " + target);
                return false;
        }
    }
    
    private boolean deployToLocalDocker(String projectName, String version, int hostPort, int containerPort) {
        // Stop existing container
        log("🛑 Stopping existing container...");
        executeCommand(new String[]{"docker", "stop", projectName}, null);
        executeCommand(new String[]{"docker", "rm", projectName}, null);
        
        // Run new container
        log("🚀 Starting new container...");
        String[] runCommand = {
            "docker", "run", "-d",
            "--name", projectName,
            "-p", hostPort + ":" + containerPort,
            "--restart", "unless-stopped",
            projectName + ":" + version
        };
        
        ProcessOutput runOutput = executeCommand(runCommand, null);
        if (runOutput != null && runOutput.isSuccess()) {
            log("✅ Container started successfully");
            log("🌐 Application available at: http://localhost:" + hostPort);
            
            // Show container logs
            ProcessOutput logsOutput = executeCommand(new String[]{"docker", "logs", "--tail", "20", projectName}, null);
            if (logsOutput != null) {
                log("\n📋 Recent logs:\n" + logsOutput.getStdout());
            }
            
            return true;
        } else {
            log("❌ Failed to start container:\n" + (runOutput != null ? runOutput.getStderr() : "Unknown error"));
            return false;
        }
    }
    
    private boolean deployViaSSH(SkillContext context) {
        String sshHost = context.getParameter("sshHost", "");
        String sshUser = context.getParameter("sshUser", "");
        String sshKeyPath = context.getParameter("sshKeyPath", "~/.ssh/id_rsa");
        String projectName = context.getParameter("projectName", "myapp");
        String version = context.getParameter("version", "1.0.0");
        
        if (sshHost.isEmpty() || sshUser.isEmpty()) {
            log("❌ SSH host and user are required");
            return false;
        }
        
        log("🔌 Connecting to " + sshUser + "@" + sshHost);
        
        // Copy Docker image to remote server (simplified - in reality you'd use registry)
        String saveCommand = "docker save " + projectName + ":" + version + " | gzip > /tmp/" + projectName + ".tar.gz";
        executeCommand(new String[]{"sh", "-c", saveCommand}, null);
        
        // SCP the image
        String[] scpCommand = {
            "scp", "-i", sshKeyPath,
            "/tmp/" + projectName + ".tar.gz",
            sshUser + "@" + sshHost + ":/tmp/"
        };
        
        ProcessOutput scpOutput = executeCommand(scpCommand, null);
        if (scpOutput == null || !scpOutput.isSuccess()) {
            log("❌ Failed to copy image to server");
            return false;
        }
        
        // SSH commands to load and run
        String[] sshCommands = {
            "ssh", "-i", sshKeyPath, sshUser + "@" + sshHost,
            "gunzip -c /tmp/" + projectName + ".tar.gz | docker load && " +
            "docker stop " + projectName + " || true && " +
            "docker rm " + projectName + " || true && " +
            "docker run -d --name " + projectName + " -p 80:8080 --restart unless-stopped " + projectName + ":" + version
        };
        
        ProcessOutput sshOutput = executeCommand(sshCommands, null);
        if (sshOutput != null && sshOutput.isSuccess()) {
            log("✅ Deployment to remote server successful");
            log("🌐 Application available at: http://" + sshHost);
            return true;
        } else {
            log("❌ Remote deployment failed:\n" + (sshOutput != null ? sshOutput.getStderr() : "Unknown error"));
            return false;
        }
    }
    
    private boolean deployToKubernetes(SkillContext context) {
        String kubeConfig = context.getParameter("kubeConfig", "~/.kube/config");
        String namespace = context.getParameter("namespace", "default");
        String deploymentName = context.getParameter("deploymentName", "myapp-deployment");
        String projectName = context.getParameter("projectName", "myapp");
        int containerPort = context.getParameter("containerPort", 8080);
        
        // Set KUBECONFIG environment variable
        System.setProperty("KUBECONFIG", kubeConfig);
        
        // Check if deployment exists
        String[] checkCommand = {
            "kubectl", "get", "deployment", deploymentName,
            "-n", namespace, "--ignore-not-found"
        };
        
        ProcessOutput checkOutput = executeCommand(checkCommand, null);
        boolean exists = checkOutput != null && !checkOutput.getStdout().trim().isEmpty();
        
        if (exists) {
            // Update existing deployment
            log("🔄 Updating existing deployment");
            String[] updateCommand = {
                "kubectl", "set", "image",
                "deployment/" + deploymentName,
                projectName + "=" + dockerImageName,
                "-n", namespace
            };
            
            ProcessOutput updateOutput = executeCommand(updateCommand, null);
            if (updateOutput != null && updateOutput.isSuccess()) {
                log("✅ Deployment updated");
                
                // Rollout status
                executeCommand(new String[]{
                    "kubectl", "rollout", "status",
                    "deployment/" + deploymentName,
                    "-n", namespace
                }, null);
                
                return true;
            }
        } else {
            // Create new deployment
            log("🆕 Creating new deployment");
            
            // Create deployment YAML
            String deploymentYaml = String.format("""
                apiVersion: apps/v1
                kind: Deployment
                metadata:
                  name: %s
                  namespace: %s
                spec:
                  replicas: 3
                  selector:
                    matchLabels:
                      app: %s
                  template:
                    metadata:
                      labels:
                        app: %s
                    spec:
                      containers:
                      - name: %s
                        image: %s
                        ports:
                        - containerPort: %d
                ---
                apiVersion: v1
                kind: Service
                metadata:
                  name: %s-service
                  namespace: %s
                spec:
                  selector:
                    app: %s
                  ports:
                  - port: 80
                    targetPort: %d
                  type: LoadBalancer
                """,
                deploymentName, namespace, projectName, projectName,
                projectName, dockerImageName, containerPort,
                projectName, namespace, projectName, containerPort
            );
            
            try {
                File tempFile = File.createTempFile("k8s-deploy", ".yaml");
                java.nio.file.Files.writeString(tempFile.toPath(), deploymentYaml);
                
                String[] applyCommand = {
                    "kubectl", "apply", "-f", tempFile.getAbsolutePath()
                };
                
                ProcessOutput applyOutput = executeCommand(applyCommand, null);
                if (applyOutput != null && applyOutput.isSuccess()) {
                    log("✅ Deployment created successfully");
                    tempFile.delete();
                    return true;
                }
                
                tempFile.delete();
            } catch (Exception e) {
                log("❌ Failed to create deployment: " + e.getMessage());
            }
        }
        
        return false;
    }
    
    private boolean deployToSwarm(SkillContext context) {
        String projectName = context.getParameter("projectName", "myapp");
        
        // Check if docker-compose.yml exists
        File composeFile = new File(project.getBasePath(), "docker-compose.yml");
        if (!composeFile.exists()) {
            // Create a simple docker-compose.yml
            String composeYaml = String.format("""
                version: '3.8'
                services:
                  %s:
                    image: %s
                    ports:
                      - "80:8080"
                    deploy:
                      replicas: 3
                      restart_policy:
                        condition: any
                """, projectName, dockerImageName);
            
            try {
                java.nio.file.Files.writeString(composeFile.toPath(), composeYaml);
                log("📝 Created docker-compose.yml");
            } catch (Exception e) {
                log("❌ Failed to create docker-compose.yml: " + e.getMessage());
                return false;
            }
        }
        
        String[] stackCommand = {
            "docker", "stack", "deploy", "-c", "docker-compose.yml", projectName
        };
        
        ProcessOutput output = executeCommand(stackCommand, null);
        if (output != null && output.isSuccess()) {
            log("✅ Deployed to Docker Swarm");
            return true;
        } else {
            log("❌ Swarm deployment failed:\n" + (output != null ? output.getStderr() : "Unknown error"));
            return false;
        }
    }
    
    private void performCleanup(SkillContext context) {
        String projectName = context.getParameter("projectName", "myapp");
        
        // Remove old images
        log("🧹 Cleaning up old images...");
        executeCommand(new String[]{
            "docker", "image", "prune", "-f", "--filter", "until=24h"
        }, null);
        
        // Remove unused containers
        executeCommand(new String[]{
            "docker", "container", "prune", "-f"
        }, null);
    }
    
    private ProcessOutput executeCommand(String[] command, String workingDir) {
        try {
            return executor.execute(command, workingDir).join();
        } catch (Exception e) {
            log("❌ Command failed: " + String.join(" ", command));
            log("   Error: " + e.getMessage());
            return null;
        }
    }
    
    private void log(String message) {
        deploymentLog.append(message).append("\n");
        System.out.println("[Deployment] " + message); // Also log to console
    }
    
    private SkillResult createFailureResult(String reason) {
        deploymentSuccessful = false;
        log("\n❌ **DEPLOYMENT FAILED**");
        log("Reason: " + reason);
        
        return new SkillResult.Builder()
            .text(deploymentLog.toString())
            .metadata("success", false)
            .metadata("reason", reason)
            .build();
    }
}