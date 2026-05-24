package com.kuai.project.ai.services;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.Messages;
import com.kuai.project.ai.services.llm.LLMService;
import com.kuai.project.ai.services.llm.LLMServiceFactory;

/**
 * Enhanced debug utility for troubleshooting all LLM providers
 */
public class EnhancedDebugUtil {
    
    /**
     * Test connection to the currently selected LLM provider
     */
    public static void testCurrentConnection(Project project) {
        LLMServiceFactory factory = new LLMServiceFactory(project);
        LLMService service = factory.getCurrentService();
        LLMService.Provider provider = service.getProvider();
        
        // First validate configuration
        String validationError = factory.validateProvider(provider);
        if (validationError != null) {
            Messages.showErrorDialog(project,
                "❌ Configuration Error:\n" + validationError,
                "Configuration Issue");
            return;
        }
        
        Messages.showInfoMessage(project,
            "Testing connection to " + provider.getDisplayName() + "...",
            "Connection Test");
        
        service.checkConnection(
            isConnected -> {
                ApplicationManager.getApplication().invokeLater(() -> {
                    if (isConnected) {
                        Messages.showInfoMessage(project,
                            "✅ Connection successful!\n" +
                            "Provider: " + provider.getDisplayName() + "\n" +
                            "Default Model: " + service.getDefaultModel(),
                            "Connection Test");
                    } else {
                        showConnectionFailureMessage(project, provider);
                    }
                });
            },
            error -> {
                ApplicationManager.getApplication().invokeLater(() -> {
                    Messages.showErrorDialog(project,
                        "❌ Connection Error:\n" + error,
                        "Connection Failed");
                });
            }
        );
    }
    
    /**
     * Test a specific provider
     */
    public static void testProvider(Project project, LLMService.Provider provider) {
        LLMServiceFactory factory = new LLMServiceFactory(project);
        
        // Validate configuration
        String validationError = factory.validateProvider(provider);
        if (validationError != null) {
            Messages.showErrorDialog(project,
                "❌ Configuration Error:\n" + validationError,
                "Configuration Issue");
            return;
        }
        
        LLMService service = factory.getService(provider);
        
        Messages.showInfoMessage(project,
            "Testing connection to " + provider.getDisplayName() + "...",
            "Connection Test");
        
        service.checkConnection(
            isConnected -> {
                ApplicationManager.getApplication().invokeLater(() -> {
                    if (isConnected) {
                        Messages.showInfoMessage(project,
                            "✅ Connection successful!\n" +
                            "Provider: " + provider.getDisplayName() + "\n" +
                            "Available Models: " + service.getAvailableModels().length,
                            "Connection Test");
                    } else {
                        showConnectionFailureMessage(project, provider);
                    }
                });
            },
            error -> {
                ApplicationManager.getApplication().invokeLater(() -> {
                    Messages.showErrorDialog(project,
                        "❌ Connection Error:\n" + error,
                        "Connection Failed");
                });
            }
        );
    }
    
    /**
     * Test model response with a simple prompt
     */
    public static void testModelResponse(Project project, String testPrompt) {
        LLMServiceFactory factory = new LLMServiceFactory(project);
        LLMService service = factory.getCurrentService();
        LLMService.Provider provider = service.getProvider();
        String model = factory.getSelectedModel(provider);
        
        Messages.showInfoMessage(project,
            "Testing " + provider.getDisplayName() + " with model: " + model + "\n" +
            "Check IDEA Event Log for details.",
            "Test Started");
        
        LLMService.RequestConfig config = new LLMService.RequestConfig(model)
            .temperature(0.7)
            .maxTokens(500)
            .stream(true);
        
        StringBuilder fullResponse = new StringBuilder();
        
        service.generateStream(
            testPrompt,
            config,
            chunk -> {
                fullResponse.append(chunk);
                System.out.println("[DEBUG] Chunk: " + chunk);
            },
            () -> {
                System.out.println("[DEBUG] Complete response: " + fullResponse.toString());
                ApplicationManager.getApplication().invokeLater(() -> {
                    Messages.showInfoMessage(project,
                        "✅ Test completed!\n" +
                        "Response length: " + fullResponse.length() + " characters\n" +
                        "Check IDEA Event Log for full response.",
                        "Test Completed");
                });
            },
            error -> {
                System.out.println("[DEBUG] Error: " + error);
                ApplicationManager.getApplication().invokeLater(() -> {
                    Messages.showErrorDialog(project,
                        "❌ Test failed:\n" + error,
                        "Test Failed");
                });
            }
        );
    }
    
    /**
     * Test code generation and extraction
     */
    public static void testCodeGeneration(Project project) {
        String testPrompt = "Create a simple Java class called HelloWorld with a main method that prints 'Hello, World!'";
        
        LLMServiceFactory factory = new LLMServiceFactory(project);
        LLMService service = factory.getCurrentService();
        LLMService.Provider provider = service.getProvider();
        String model = factory.getSelectedModel(provider);
        
        Messages.showInfoMessage(project,
            "Testing code generation...\n" +
            "Provider: " + provider.getDisplayName() + "\n" +
            "Model: " + model,
            "Code Generation Test");
        
        LLMService.RequestConfig config = new LLMService.RequestConfig(model)
            .temperature(0.3)
            .maxTokens(1000)
            .systemPrompt("You are a code generator. Always wrap code in markdown code blocks with the filename specified.")
            .stream(true);
        
        StringBuilder fullResponse = new StringBuilder();
        
        service.generateStream(
            testPrompt,
            config,
            chunk -> fullResponse.append(chunk),
            () -> {
                ApplicationManager.getApplication().invokeLater(() -> {
                    // Try to extract code
                    java.util.List<EnhancedCodeExtractor.CodeFile> files = 
                        EnhancedCodeExtractor.extractCodeFiles(fullResponse.toString());
                    
                    String summary = EnhancedCodeExtractor.generateSummary(files, files.size());
                    
                    Messages.showInfoMessage(project,
                        "✅ Code generation test completed!\n\n" + summary,
                        "Code Generation Test");
                });
            },
            error -> {
                ApplicationManager.getApplication().invokeLater(() -> {
                    Messages.showErrorDialog(project,
                        "❌ Code generation test failed:\n" + error,
                        "Test Failed");
                });
            }
        );
    }
    
    /**
     * Get provider status information
     */
    public static String getProviderStatus(Project project) {
        LLMServiceFactory factory = new LLMServiceFactory(project);
        StringBuilder status = new StringBuilder();
        
        status.append("=== LLM Provider Status ===\n\n");
        
        LLMService.Provider selected = factory.getSelectedProvider();
        status.append("Currently Selected: ").append(selected.getDisplayName()).append("\n\n");
        
        status.append("Configured Providers:\n");
        for (LLMService.Provider provider : LLMService.Provider.values()) {
            boolean configured = factory.isProviderConfigured(provider);
            String configStatus = configured ? "✅" : "❌";
            status.append(configStatus).append(" ").append(provider.getDisplayName());
            
            if (configured) {
                try {
                    LLMService service = factory.getService(provider);
                    status.append(" - Model: ").append(factory.getSelectedModel(provider));
                } catch (Exception e) {
                    status.append(" - Error: ").append(e.getMessage());
                }
            } else {
                String validation = factory.validateProvider(provider);
                if (validation != null) {
                    status.append(" - ").append(validation);
                }
            }
            status.append("\n");
        }
        
        return status.toString();
    }
    
    /**
     * Show provider-specific connection failure message
     */
    private static void showConnectionFailureMessage(Project project, LLMService.Provider provider) {
        String message;
        
        switch (provider) {
            case OLLAMA:
                message = "❌ Connection failed!\nPlease ensure:\n" +
                    "1. Ollama is running (run 'ollama serve' in terminal)\n" +
                    "2. The model is downloaded (run 'ollama pull qwen2.5-coder:3b')\n" +
                    "3. URL is correct (default: http://localhost:11434)";
                break;
                
            case OPENAI:
                message = "❌ Connection failed!\nPlease ensure:\n" +
                    "1. Your OpenAI API key is valid\n" +
                    "2. You have sufficient API credits\n" +
                    "3. The API endpoint is accessible";
                break;
                
            case ANTHROPIC:
                message = "❌ Connection failed!\nPlease ensure:\n" +
                    "1. Your Anthropic API key is valid\n" +
                    "2. You have access to Claude API\n" +
                    "3. The API endpoint is accessible";
                break;
                
            case GOOGLE:
                message = "❌ Connection failed!\nPlease ensure:\n" +
                    "1. Your Google API key is valid\n" +
                    "2. Gemini API is enabled for your project\n" +
                    "3. The API endpoint is accessible";
                break;
                
            case XAI:
                message = "❌ Connection failed!\nPlease ensure:\n" +
                    "1. Your xAI API key is valid\n" +
                    "2. You have access to Grok API\n" +
                    "3. The API endpoint is accessible";
                break;
                
            default:
                message = "❌ Connection failed!\nPlease check your API key and network connection.";
                break;
        }
        
        Messages.showErrorDialog(project, message, "Connection Failed");
    }
}