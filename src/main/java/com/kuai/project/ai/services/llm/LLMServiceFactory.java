package com.kuai.project.ai.services.llm;

import com.intellij.ide.util.PropertiesComponent;
import com.intellij.openapi.project.Project;

import java.util.HashMap;
import java.util.Map;

/**
 * Factory and configuration manager for LLM services
 * Handles service creation, API key management, and provider selection
 */
public class LLMServiceFactory {
    
    private static final String PREF_SELECTED_PROVIDER = "llm.selected.provider";
    private static final String PREF_API_KEY_PREFIX = "llm.apikey.";
    private static final String PREF_BASE_URL_PREFIX = "llm.baseurl.";
    private static final String PREF_MODEL_PREFIX = "llm.model.";
    
    private final Project project;
    private final Map<LLMService.Provider, LLMService> serviceCache;
    
    public LLMServiceFactory(Project project) {
        this.project = project;
        this.serviceCache = new HashMap<>();
    }
    
    /**
     * Get the currently selected LLM service
     */
    public LLMService getCurrentService() {
        LLMService.Provider provider = getSelectedProvider();
        return getService(provider);
    }
    
    /**
     * Get service for a specific provider
     */
    public LLMService getService(LLMService.Provider provider) {
        if (serviceCache.containsKey(provider)) {
            return serviceCache.get(provider);
        }
        
        LLMService service = createService(provider);
        serviceCache.put(provider, service);
        return service;
    }
    
    /**
     * Create a new service instance
     */
    private LLMService createService(LLMService.Provider provider) {
        String apiKey = getApiKey(provider);
        String baseUrl = getBaseUrl(provider);
        
        switch (provider) {
            case OLLAMA:
                return new OllamaServiceImpl(baseUrl != null ? baseUrl : provider.getDefaultBaseUrl());
                
            case OPENAI:
                if (apiKey == null || apiKey.isEmpty()) {
                    throw new IllegalStateException("OpenAI API key not configured");
                }
                return baseUrl != null ? 
                    new OpenAIService(apiKey, baseUrl) : 
                    new OpenAIService(apiKey);
                    
            case ANTHROPIC:
                if (apiKey == null || apiKey.isEmpty()) {
                    throw new IllegalStateException("Anthropic API key not configured");
                }
                return baseUrl != null ? 
                    new AnthropicService(apiKey, baseUrl) : 
                    new AnthropicService(apiKey);
                    
            case GOOGLE:
                if (apiKey == null || apiKey.isEmpty()) {
                    throw new IllegalStateException("Google API key not configured");
                }
                return baseUrl != null ? 
                    new GoogleGeminiService(apiKey, baseUrl) : 
                    new GoogleGeminiService(apiKey);
                    
            case XAI:
                if (apiKey == null || apiKey.isEmpty()) {
                    throw new IllegalStateException("xAI API key not configured");
                }
                return baseUrl != null ? 
                    new XAIGrokService(apiKey, baseUrl) : 
                    new XAIGrokService(apiKey);
                    
            default:
                throw new IllegalArgumentException("Unsupported provider: " + provider);
        }
    }
    
    /**
     * Get selected provider
     */
    public LLMService.Provider getSelectedProvider() {
        PropertiesComponent props = PropertiesComponent.getInstance(project);
        String providerName = props.getValue(PREF_SELECTED_PROVIDER, LLMService.Provider.OLLAMA.name());
        
        try {
            return LLMService.Provider.valueOf(providerName);
        } catch (IllegalArgumentException e) {
            return LLMService.Provider.OLLAMA;
        }
    }
    
    /**
     * Set selected provider
     */
    public void setSelectedProvider(LLMService.Provider provider) {
        PropertiesComponent props = PropertiesComponent.getInstance(project);
        props.setValue(PREF_SELECTED_PROVIDER, provider.name());
        serviceCache.remove(provider); // Clear cache to force recreation
    }
    
    /**
     * Get API key for provider
     */
    public String getApiKey(LLMService.Provider provider) {
        PropertiesComponent props = PropertiesComponent.getInstance(project);
        return props.getValue(PREF_API_KEY_PREFIX + provider.name());
    }
    
    /**
     * Set API key for provider
     */
    public void setApiKey(LLMService.Provider provider, String apiKey) {
        PropertiesComponent props = PropertiesComponent.getInstance(project);
        props.setValue(PREF_API_KEY_PREFIX + provider.name(), apiKey);
        serviceCache.remove(provider); // Clear cache to force recreation
    }
    
    /**
     * Get base URL for provider
     */
    public String getBaseUrl(LLMService.Provider provider) {
        PropertiesComponent props = PropertiesComponent.getInstance(project);
        String url = props.getValue(PREF_BASE_URL_PREFIX + provider.name());
        return url != null && !url.isEmpty() ? url : provider.getDefaultBaseUrl();
    }
    
    /**
     * Set base URL for provider
     */
    public void setBaseUrl(LLMService.Provider provider, String baseUrl) {
        PropertiesComponent props = PropertiesComponent.getInstance(project);
        props.setValue(PREF_BASE_URL_PREFIX + provider.name(), baseUrl);
        serviceCache.remove(provider); // Clear cache to force recreation
    }
    
    /**
     * Get selected model for provider
     */
    public String getSelectedModel(LLMService.Provider provider) {
        PropertiesComponent props = PropertiesComponent.getInstance(project);
        String model = props.getValue(PREF_MODEL_PREFIX + provider.name());
        
        if (model != null && !model.isEmpty()) {
            return model;
        }
        
        // Return default model
        LLMService service = getService(provider);
        return service.getDefaultModel();
    }
    
    /**
     * Set selected model for provider
     */
    public void setSelectedModel(LLMService.Provider provider, String model) {
        PropertiesComponent props = PropertiesComponent.getInstance(project);
        props.setValue(PREF_MODEL_PREFIX + provider.name(), model);
    }
    
    /**
     * Check if provider is configured
     */
    public boolean isProviderConfigured(LLMService.Provider provider) {
        if (!provider.equals(LLMService.Provider.OLLAMA)) {
            String apiKey = getApiKey(provider);
            if (apiKey == null || apiKey.isEmpty()) {
                return false;
            }
            
            LLMService service = getService(provider);
            return service.isApiKeyValid(apiKey);
        }
        return true; // Ollama doesn't require API key
    }
    
    /**
     * Get all available providers
     */
    public LLMService.Provider[] getAllProviders() {
        return LLMService.Provider.values();
    }
    
    /**
     * Get all configured providers
     */
    public LLMService.Provider[] getConfiguredProviders() {
        return java.util.Arrays.stream(LLMService.Provider.values())
            .filter(this::isProviderConfigured)
            .toArray(LLMService.Provider[]::new);
    }
    
    /**
     * Clear service cache
     */
    public void clearCache() {
        serviceCache.clear();
    }
    
    /**
     * Validate configuration for a provider
     */
    public String validateProvider(LLMService.Provider provider) {
        try {
            if (provider.equals(LLMService.Provider.OLLAMA)) {
                return null; // Ollama validation happens on connection
            }
            
            String apiKey = getApiKey(provider);
            if (apiKey == null || apiKey.isEmpty()) {
                return "API key is required for " + provider.getDisplayName();
            }
            
            LLMService service = getService(provider);
            if (!service.isApiKeyValid(apiKey)) {
                return "Invalid API key format for " + provider.getDisplayName();
            }
            
            return null; // Valid
        } catch (Exception e) {
            return "Error validating provider: " + e.getMessage();
        }
    }
}