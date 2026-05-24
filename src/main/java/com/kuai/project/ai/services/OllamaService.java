package com.kuai.project.ai.services;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import okhttp3.*;
import okio.BufferedSource;

import java.io.IOException;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Service class to communicate with AI models (Ollama or local DeepSeek)
 */
public class OllamaService {
    private static final String DEFAULT_OLLAMA_URL = "http://localhost:11434";
    private static final String DEFAULT_DEEPSEEK_LOCAL_URL = "http://localhost:8080";
    private static final String OLLAMA_MODEL_NAME = "qwen2.5-coder:3b";
    private static final String DEEPSEEK_CODER_MODEL_NAME = "deepseek-coder:latest";
    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");
    
    private final OkHttpClient client;
    private final Gson gson;
    private String serviceUrl;
    private ModelType modelType;
    private String customModelName;

    public enum ModelType {
        OLLAMA("Ollama"),
        DEEPSEEK_LOCAL("DeepSeek Coder (Local)"),
        CUSTOM("Custom Model");
        
        private final String displayName;
        
        ModelType(String displayName) {
            this.displayName = displayName;
        }
        
        public String getDisplayName() {
            return displayName;
        }
    }

    public OllamaService() {
        this.client = new OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(300, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .build();
        this.gson = new Gson();
        this.serviceUrl = DEFAULT_OLLAMA_URL;
        this.modelType = ModelType.OLLAMA;
        this.customModelName = OLLAMA_MODEL_NAME;
    }

    /**
     * Configure the service for a specific model type
     */
    public void configure(ModelType modelType, String customUrl, String customModelName) {
        this.modelType = modelType;
        
        switch (modelType) {
            case OLLAMA:
                this.serviceUrl = customUrl != null && !customUrl.trim().isEmpty() ? 
                    customUrl : DEFAULT_OLLAMA_URL;
                this.customModelName = customModelName != null && !customModelName.trim().isEmpty() ?
                    customModelName : OLLAMA_MODEL_NAME;
                break;
                
            case DEEPSEEK_LOCAL:
                this.serviceUrl = customUrl != null && !customUrl.trim().isEmpty() ?
                    customUrl : DEFAULT_DEEPSEEK_LOCAL_URL;
                this.customModelName = customModelName != null && !customModelName.trim().isEmpty() ?
                    customModelName : DEEPSEEK_CODER_MODEL_NAME;
                break;
                
            case CUSTOM:
                this.serviceUrl = customUrl != null && !customUrl.trim().isEmpty() ?
                    customUrl : DEFAULT_OLLAMA_URL;
                this.customModelName = customModelName != null && !customModelName.trim().isEmpty() ?
                    customModelName : OLLAMA_MODEL_NAME;
                break;
        }
    }

    /**
     * Set custom service URL
     */
    public void setServiceUrl(String url) {
        this.serviceUrl = url;
    }

    /**
     * Set custom model name
     */
    public void setCustomModelName(String modelName) {
        this.customModelName = modelName;
    }

    /**
     * Get current model type
     */
    public ModelType getModelType() {
        return modelType;
    }

    /**
     * Get current model name
     */
    public String getModelName() {
        return customModelName;
    }

    /**
     * Get current service URL
     */
    public String getServiceUrl() {
        return serviceUrl;
    }

    /**
     * Generate response from the model with streaming support
     * @param prompt The prompt to send to the model
     * @param onChunk Callback for each chunk of the response
     * @param onComplete Callback when generation is complete
     * @param onError Callback for errors
     */
    public void generateStream(String prompt, Consumer<String> onChunk, Runnable onComplete, Consumer<String> onError) {
        new Thread(() -> {
            try {
                JsonObject requestBody = new JsonObject();
                
                // Different models might have different request formats
                if (modelType == ModelType.DEEPSEEK_LOCAL) {
                    // Format for DeepSeek Coder API (assuming OpenAI-compatible API)
                    requestBody.addProperty("model", customModelName);
                    requestBody.addProperty("prompt", prompt);
                    requestBody.addProperty("stream", true);
                    requestBody.addProperty("temperature", 0.1);
                    requestBody.addProperty("max_tokens", 8192);
                    
                    // Add messages array for chat format (if using chat endpoint)
                    // Uncomment if your DeepSeek setup uses chat format
                    /*
                    JsonArray messages = new JsonArray();
                    JsonObject message = new JsonObject();
                    message.addProperty("role", "user");
                    message.addProperty("content", prompt);
                    messages.add(message);
                    requestBody.add("messages", messages);
                    */
                } else {
                    // Default Ollama format
                    requestBody.addProperty("model", customModelName);
                    requestBody.addProperty("prompt", prompt);
                    requestBody.addProperty("stream", true);
                }

                String endpoint = "/api/generate";
                // If using OpenAI-compatible API, use /v1/completions or /v1/chat/completions
                if (modelType == ModelType.DEEPSEEK_LOCAL) {
                    endpoint = "/v1/completions"; // or "/v1/chat/completions" for chat format
                }

                Request request = new Request.Builder()
                        .url(serviceUrl + endpoint)
                        .post(RequestBody.create(gson.toJson(requestBody), JSON))
                        .addHeader("Content-Type", "application/json")
                        .addHeader("Accept", "application/json")
                        .build();

                final String finalEndpoint = endpoint; // for use in inner class
                client.newCall(request).enqueue(new Callback() {
                    @Override
                    public void onFailure(Call call, IOException e) {
                        onError.accept("Connection error: " + e.getMessage() + 
                                "\n\nPlease ensure the AI service is running at: " + serviceUrl);
                    }

                    @Override
                    public void onResponse(Call call, Response response) throws IOException {
                        if (!response.isSuccessful()) {
                            onError.accept("HTTP error: " + response.code() + " - " + response.message() +
                                    "\nURL: " + serviceUrl + finalEndpoint);
                            return;
                        }

                        try (ResponseBody responseBody = response.body()) {
                            if (responseBody == null) {
                                onError.accept("Empty response body");
                                return;
                            }

                            BufferedSource source = responseBody.source();
                            String line;
                            
                            while (!source.exhausted()) {
                                try {
                                    line = source.readUtf8Line();
                                    if (line == null) break;
                                    
                                    if (!line.trim().isEmpty()) {
                                        // Skip SSE prefix if present
                                        if (line.startsWith("data: ")) {
                                            line = line.substring(6);
                                        }
                                        
                                        if (line.equals("[DONE]")) {
                                            break;
                                        }
                                        
                                        JsonObject jsonResponse = gson.fromJson(line, JsonObject.class);
                                        String chunk = extractChunkFromResponse(jsonResponse);
                                        
                                        if (chunk != null && !chunk.isEmpty()) {
                                            onChunk.accept(chunk);
                                        }
                                        
                                        if (jsonResponse.has("done") && jsonResponse.get("done").getAsBoolean()) {
                                            break;
                                        }
                                        
                                        // Check for finish reason in OpenAI format
                                        if (jsonResponse.has("choices") && jsonResponse.getAsJsonArray("choices").size() > 0) {
                                            JsonObject choice = jsonResponse.getAsJsonArray("choices").get(0).getAsJsonObject();
                                            if (choice.has("finish_reason") && !choice.get("finish_reason").isJsonNull()) {
                                                if (!choice.get("finish_reason").getAsString().equals("null")) {
                                                    break;
                                                }
                                            }
                                        }
                                    }
                                } catch (Exception e) {
                                    // Skip malformed JSON lines
                                    System.err.println("Skipping malformed JSON line: " + e.getMessage());
                                }
                            }
                            
                            onComplete.run();
                        } catch (Exception e) {
                            onError.accept("Error processing stream: " + e.getMessage());
                        }
                    }
                });
                
            } catch (Exception e) {
                onError.accept("Error: " + e.getMessage());
            }
        }).start();
    }

    /**
     * Extract text chunk from different response formats
     */
    private String extractChunkFromResponse(JsonObject jsonResponse) {
        if (modelType == ModelType.DEEPSEEK_LOCAL) {
            // OpenAI-compatible format
            if (jsonResponse.has("choices") && jsonResponse.getAsJsonArray("choices").size() > 0) {
                JsonObject choice = jsonResponse.getAsJsonArray("choices").get(0).getAsJsonObject();
                
                if (choice.has("delta") && choice.get("delta").isJsonObject()) {
                    // Chat format
                    JsonObject delta = choice.getAsJsonObject("delta");
                    if (delta.has("content")) {
                        return delta.get("content").getAsString();
                    }
                } else if (choice.has("text")) {
                    // Completion format
                    return choice.get("text").getAsString();
                }
            }
        } else {
            // Ollama format
            if (jsonResponse.has("response")) {
                return jsonResponse.get("response").getAsString();
            }
        }
        
        return "";
    }

    /**
     * Check if the AI service is running and the model is available
     */
    public void checkConnection(Consumer<Boolean> callback, Consumer<String> onError) {
        new Thread(() -> {
            try {
                Request request = null;
                
                if (modelType == ModelType.DEEPSEEK_LOCAL) {
                    // Check DeepSeek model availability
                    request = new Request.Builder()
                            .url(serviceUrl + "/v1/models")
                            .get()
                            .addHeader("Content-Type", "application/json")
                            .build();
                } else {
                    // Check Ollama model availability
                    request = new Request.Builder()
                            .url(serviceUrl + "/api/tags")
                            .get()
                            .build();
                }

                try (Response response = client.newCall(request).execute()) {
                    if (response.isSuccessful()) {
                        ResponseBody body = response.body();
                        if (body != null) {
                            String responseStr = body.string();
                            
                            if (modelType == ModelType.DEEPSEEK_LOCAL) {
                                // Parse OpenAI-compatible models response
                                JsonObject jsonResponse = gson.fromJson(responseStr, JsonObject.class);
                                if (jsonResponse.has("data")) {
                                    callback.accept(true);
                                    return;
                                }
                            } else {
                                // Parse Ollama tags response
                                JsonObject jsonResponse = gson.fromJson(responseStr, JsonObject.class);
                                if (jsonResponse.has("models")) {
                                    callback.accept(true);
                                    return;
                                }
                            }
                        }
                    }
                    callback.accept(false);
                }
            } catch (Exception e) {
                onError.accept("Cannot connect to " + modelType.getDisplayName() + 
                        " at " + serviceUrl + ": " + e.getMessage());
                callback.accept(false);
            }
        }).start();
    }

    /**
     * Pull the model if it's not available (Ollama only)
     */
    public void pullModel(Consumer<String> onProgress, Runnable onComplete, Consumer<String> onError) {
        if (modelType != ModelType.OLLAMA) {
            onError.accept("Model pulling is only supported for Ollama models");
            return;
        }
        
        new Thread(() -> {
            try {
                JsonObject requestBody = new JsonObject();
                requestBody.addProperty("name", customModelName);
                requestBody.addProperty("stream", true);

                Request request = new Request.Builder()
                        .url(serviceUrl + "/api/pull")
                        .post(RequestBody.create(gson.toJson(requestBody), JSON))
                        .build();

                client.newCall(request).enqueue(new Callback() {
                    @Override
                    public void onFailure(Call call, IOException e) {
                        onError.accept("Failed to pull model: " + e.getMessage());
                    }

                    @Override
                    public void onResponse(Call call, Response response) throws IOException {
                        if (!response.isSuccessful()) {
                            onError.accept("Failed to pull model: " + response.message());
                            return;
                        }

                        try (ResponseBody responseBody = response.body()) {
                            if (responseBody == null) {
                                onError.accept("Empty response");
                                return;
                            }

                            BufferedSource source = responseBody.source();
                            String line;
                            
                            while (!source.exhausted()) {
                                try {
                                    line = source.readUtf8Line();
                                    if (line == null) break;
                                    
                                    if (!line.trim().isEmpty()) {
                                        JsonObject jsonResponse = gson.fromJson(line, JsonObject.class);
                                        if (jsonResponse.has("status")) {
                                            onProgress.accept(jsonResponse.get("status").getAsString());
                                        }
                                    }
                                } catch (Exception e) {
                                    // Skip malformed JSON
                                    System.err.println("Skipping malformed JSON line: " + e.getMessage());
                                }
                            }
                            
                            onComplete.run();
                        } catch (Exception e) {
                            onError.accept("Error processing stream: " + e.getMessage());
                        }
                    }
                });
                
            } catch (Exception e) {
                onError.accept("Error pulling model: " + e.getMessage());
            }
        }).start();
    }

    /**
     * Test the connection with a simple prompt
     */
    public void testConnection(String testPrompt, Consumer<String> onResponse, Consumer<String> onError) {
        generateStream(testPrompt, 
            chunk -> onResponse.accept("✓ Receiving chunks..."),
            () -> onResponse.accept("✓ Connection test successful!"),
            onError
        );
    }
}