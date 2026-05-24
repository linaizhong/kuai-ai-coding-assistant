package com.kuai.project.ai.examples;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kuai.project.ai.services.llm.LLMService;
import com.kuai.project.ai.services.llm.StreamController;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

/**
 * Ollama local LLM service implementation with StreamController support
 * Compatible with the unified LLMService interface
 */
public class OllamaServiceImpl implements LLMService {
    
    private static final String[] AVAILABLE_MODELS = {
        "qwen2.5-coder:latest",
        "qwen2.5-coder:7b",
        "qwen2.5-coder:3b",
        "codellama:latest",
        "deepseek-coder:latest",
        "llama3:latest",
        "mistral:latest"
    };
    
    private final String baseUrl;
    
    public OllamaServiceImpl() {
        this(Provider.OLLAMA.getDefaultBaseUrl());
    }
    
    public OllamaServiceImpl(String baseUrl) {
        this.baseUrl = baseUrl;
    }
    
    @Override
    public Provider getProvider() {
        return Provider.OLLAMA;
    }
    
    @Override
    public void checkConnection(Consumer<Boolean> onSuccess, Consumer<String> onError) {
        new Thread(() -> {
            try {
                URL url = new URL(baseUrl + "/api/tags");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(5000);
                conn.setReadTimeout(5000);
                
                int responseCode = conn.getResponseCode();
                if (responseCode == 200) {
                    onSuccess.accept(true);
                } else {
                    onError.accept("Ollama service returned status: " + responseCode);
                }
                conn.disconnect();
            } catch (Exception e) {
                onError.accept("Cannot connect to Ollama: " + e.getMessage());
            }
        }).start();
    }
    
    /**
     * Generate stream with StreamController support
     */
    public void generateStreamWithController(String prompt, RequestConfig config, 
                                             StreamController controller,
                                             Consumer<String> onChunk, 
                                             Runnable onComplete, 
                                             Consumer<String> onError) {
        Thread streamThread = new Thread(() -> {
            try {
                controller.start();
                
                URL url = new URL(baseUrl + "/api/generate");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setDoOutput(true);
                
                JsonObject requestBody = buildRequestBody(prompt, config, true);
                
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(requestBody.toString().getBytes(StandardCharsets.UTF_8));
                }
                
                int responseCode = conn.getResponseCode();
                if (responseCode == 200) {
                    BufferedReader br = new BufferedReader(
                        new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8)
                    );
                    
                    // Start consumer thread
                    Thread consumerThread = new Thread(() -> {
                        try {
                            while (!controller.shouldStop()) {
                                String chunk = controller.getChunk();
                                if (chunk != null) {
                                    onChunk.accept(chunk);
                                } else {
                                    break;
                                }
                            }
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                        }
                    });
                    controller.setConsumerThread(consumerThread);
                    consumerThread.start();
                    
                    // Read stream and add to queue
                    String line;
                    while ((line = br.readLine()) != null && !controller.shouldStop()) {
                        try {
                            JsonObject json = JsonParser.parseString(line).getAsJsonObject();
                            
                            if (json.has("response")) {
                                String chunk = json.get("response").getAsString();
                                controller.addChunk(chunk);
                            }
                            
                            if (json.has("done") && json.get("done").getAsBoolean()) {
                                break;
                            }
                        } catch (Exception e) {
                            // Skip invalid JSON lines
                        }
                    }
                    
                    br.close();
                    conn.disconnect();
                    
                    // Wait for consumer to finish
                    consumerThread.join(1000);
                    
                    if (!controller.shouldStop()) {
                        controller.complete();
                        onComplete.run();
                    }
                } else {
                    controller.error();
                    handleError(conn, onError);
                }
            } catch (InterruptedException e) {
                controller.stop();
                Thread.currentThread().interrupt();
            } catch (Exception e) {
                controller.error();
                onError.accept("Error: " + e.getMessage());
            }
        });
        
        controller.setStreamThread(streamThread);
        streamThread.start();
    }
    
    @Override
    public void generateStream(String prompt, RequestConfig config, Consumer<String> onChunk, 
                               Runnable onComplete, Consumer<String> onError) {
        new Thread(() -> {
            try {
                URL url = new URL(baseUrl + "/api/generate");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setDoOutput(true);
                
                JsonObject requestBody = buildRequestBody(prompt, config, true);
                
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(requestBody.toString().getBytes(StandardCharsets.UTF_8));
                }
                
                int responseCode = conn.getResponseCode();
                if (responseCode == 200) {
                    BufferedReader br = new BufferedReader(
                        new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8)
                    );
                    
                    String line;
                    while ((line = br.readLine()) != null) {
                        try {
                            JsonObject json = JsonParser.parseString(line).getAsJsonObject();
                            
                            if (json.has("response")) {
                                String chunk = json.get("response").getAsString();
                                onChunk.accept(chunk);
                            }
                            
                            if (json.has("done") && json.get("done").getAsBoolean()) {
                                break;
                            }
                        } catch (Exception e) {
                            // Skip invalid JSON lines
                        }
                    }
                    br.close();
                    onComplete.run();
                } else {
                    handleError(conn, onError);
                }
                conn.disconnect();
            } catch (Exception e) {
                onError.accept("Error: " + e.getMessage());
            }
        }).start();
    }
    
    @Override
    public void generate(String prompt, RequestConfig config, Consumer<String> onSuccess, 
                        Consumer<String> onError) {
        StringBuilder fullResponse = new StringBuilder();
        
        generateStream(prompt, config,
            chunk -> fullResponse.append(chunk),
            () -> onSuccess.accept(fullResponse.toString()),
            onError
        );
    }
    
    private JsonObject buildRequestBody(String prompt, RequestConfig config, boolean stream) {
        JsonObject requestBody = new JsonObject();
        requestBody.addProperty("model", config.getModel());
        requestBody.addProperty("stream", stream);
        
        // Build prompt with system message if provided
        String fullPrompt = prompt;
        if (config.getSystemPrompt() != null && !config.getSystemPrompt().isEmpty()) {
            fullPrompt = config.getSystemPrompt() + "\n\n" + prompt;
        }
        requestBody.addProperty("prompt", fullPrompt);
        
        // Options
        JsonObject options = new JsonObject();
        options.addProperty("temperature", config.getTemperature());
        options.addProperty("num_predict", config.getMaxTokens());
        requestBody.add("options", options);
        
        return requestBody;
    }
    
    private void handleError(HttpURLConnection conn, Consumer<String> onError) throws Exception {
        BufferedReader br = new BufferedReader(
            new InputStreamReader(conn.getErrorStream(), StandardCharsets.UTF_8)
        );
        StringBuilder response = new StringBuilder();
        String line;
        while ((line = br.readLine()) != null) {
            response.append(line);
        }
        onError.accept("Ollama Error: " + response.toString());
    }
    
    @Override
    public String[] getAvailableModels() {
        return AVAILABLE_MODELS;
    }
    
    @Override
    public String getDefaultModel() {
        return "qwen2.5-coder:latest";
    }
    
    @Override
    public boolean requiresApiKey() {
        return false;
    }
    
    @Override
    public boolean isApiKeyValid(String apiKey) {
        return true; // Ollama doesn't require API key
    }
}