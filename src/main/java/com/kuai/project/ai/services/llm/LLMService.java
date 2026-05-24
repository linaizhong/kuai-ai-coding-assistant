package com.kuai.project.ai.services.llm;

import java.util.function.Consumer;

/**
 * Unified interface for all LLM service providers
 * Supports streaming and non-streaming responses
 */
public interface LLMService {
    
    /**
     * Provider identifier
     */
    enum Provider {
        OLLAMA("Ollama (Local)", "http://localhost:11434"),
        OPENAI("OpenAI (GPT)", "https://api.openai.com/v1"),
        ANTHROPIC("Anthropic (Claude)", "https://api.anthropic.com/v1"),
        XAI("xAI (Grok)", "https://api.x.ai/v1"),
        GOOGLE("Google (Gemini)", "https://generativelanguage.googleapis.com/v1beta"),
        DEEPSEEK("DeepSeek", "https://api.deepseek.com"),
        MISTRAL("Mistral AI", "https://api.mistral.ai/v1"),
        COHERE("Cohere", "https://api.cohere.ai/v1");
        
        private final String displayName;
        private final String defaultBaseUrl;
        
        Provider(String displayName, String defaultBaseUrl) {
            this.displayName = displayName;
            this.defaultBaseUrl = defaultBaseUrl;
        }
        
        public String getDisplayName() {
            return displayName;
        }
        
        public String getDefaultBaseUrl() {
            return defaultBaseUrl;
        }
    }
    
    /**
     * Configuration for LLM requests
     */
    class RequestConfig {
        private String model;
        private double temperature = 0.7;
        private int maxTokens = 4096;
        private String systemPrompt;
        private boolean stream = true;
        
        public RequestConfig(String model) {
            this.model = model;
        }
        
        public RequestConfig model(String model) {
            this.model = model;
            return this;
        }
        
        public RequestConfig temperature(double temperature) {
            this.temperature = temperature;
            return this;
        }
        
        public RequestConfig maxTokens(int maxTokens) {
            this.maxTokens = maxTokens;
            return this;
        }
        
        public RequestConfig systemPrompt(String systemPrompt) {
            this.systemPrompt = systemPrompt;
            return this;
        }
        
        public RequestConfig stream(boolean stream) {
            this.stream = stream;
            return this;
        }
        
        // Getters
        public String getModel() { return model; }
        public double getTemperature() { return temperature; }
        public int getMaxTokens() { return maxTokens; }
        public String getSystemPrompt() { return systemPrompt; }
        public boolean isStream() { return stream; }
    }
    
    /**
     * Get the provider type
     */
    Provider getProvider();
    
    /**
     * Check if the service is properly configured and available
     */
    void checkConnection(Consumer<Boolean> onSuccess, Consumer<String> onError);
    
    /**
     * Generate a streaming response
     */
    void generateStream(
        String prompt,
        RequestConfig config,
        Consumer<String> onChunk,
        Runnable onComplete,
        Consumer<String> onError
    );
    
    /**
     * Generate a non-streaming response
     */
    void generate(
        String prompt,
        RequestConfig config,
        Consumer<String> onSuccess,
        Consumer<String> onError
    );
    
    /**
     * Get available models for this provider
     */
    String[] getAvailableModels();
    
    /**
     * Get the default model for this provider
     */
    String getDefaultModel();
    
    /**
     * Check if API key is required
     */
    boolean requiresApiKey();
    
    /**
     * Validate API key format
     */
    boolean isApiKeyValid(String apiKey);
}