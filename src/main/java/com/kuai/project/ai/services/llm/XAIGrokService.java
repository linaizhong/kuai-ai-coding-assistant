package com.kuai.project.ai.services.llm;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

/**
 * xAI Grok API integration
 * Supports: Grok models from xAI
 */
public class XAIGrokService implements LLMService {
    
    private static final String[] AVAILABLE_MODELS = {
        "grok-beta",
        "grok-vision-beta"
    };
    
    private final String apiKey;
    private final String baseUrl;
    
    public XAIGrokService(String apiKey) {
        this(apiKey, Provider.XAI.getDefaultBaseUrl());
    }
    
    public XAIGrokService(String apiKey, String baseUrl) {
        this.apiKey = apiKey;
        this.baseUrl = baseUrl;
    }
    
    @Override
    public Provider getProvider() {
        return Provider.XAI;
    }
    
    @Override
    public void checkConnection(Consumer<Boolean> onSuccess, Consumer<String> onError) {
        new Thread(() -> {
            try {
                URL url = new URL(baseUrl + "/models");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setRequestProperty("Authorization", "Bearer " + apiKey);
                conn.setRequestProperty("Content-Type", "application/json");
                
                int responseCode = conn.getResponseCode();
                onSuccess.accept(responseCode == 200);
                conn.disconnect();
            } catch (Exception e) {
                onError.accept("Error: " + e.getMessage());
            }
        }).start();
    }
    
    @Override
    public void generateStream(String prompt, RequestConfig config, Consumer<String> onChunk, 
                               Runnable onComplete, Consumer<String> onError) {
        new Thread(() -> {
            try {
                URL url = new URL(baseUrl + "/chat/completions");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Authorization", "Bearer " + apiKey);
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
                        if (line.startsWith("data: ")) {
                            String data = line.substring(6);
                            if (data.equals("[DONE]")) {
                                break;
                            }
                            
                            try {
                                JsonObject json = JsonParser.parseString(data).getAsJsonObject();
                                JsonArray choices = json.getAsJsonArray("choices");
                                if (choices != null && choices.size() > 0) {
                                    JsonObject delta = choices.get(0).getAsJsonObject()
                                        .getAsJsonObject("delta");
                                    if (delta != null && delta.has("content")) {
                                        String content = delta.get("content").getAsString();
                                        onChunk.accept(content);
                                    }
                                }
                            } catch (Exception e) {
                                // Skip invalid JSON chunks
                            }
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
        new Thread(() -> {
            try {
                URL url = new URL(baseUrl + "/chat/completions");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Authorization", "Bearer " + apiKey);
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setDoOutput(true);
                
                JsonObject requestBody = buildRequestBody(prompt, config, false);
                
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(requestBody.toString().getBytes(StandardCharsets.UTF_8));
                }
                
                int responseCode = conn.getResponseCode();
                if (responseCode == 200) {
                    BufferedReader br = new BufferedReader(
                        new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8)
                    );
                    StringBuilder response = new StringBuilder();
                    String line;
                    while ((line = br.readLine()) != null) {
                        response.append(line);
                    }
                    
                    JsonObject json = JsonParser.parseString(response.toString()).getAsJsonObject();
                    JsonArray choices = json.getAsJsonArray("choices");
                    if (choices != null && choices.size() > 0) {
                        String content = choices.get(0).getAsJsonObject()
                            .getAsJsonObject("message")
                            .get("content").getAsString();
                        onSuccess.accept(content);
                    }
                } else {
                    handleError(conn, onError);
                }
                conn.disconnect();
            } catch (Exception e) {
                onError.accept("Error: " + e.getMessage());
            }
        }).start();
    }
    
    private JsonObject buildRequestBody(String prompt, RequestConfig config, boolean stream) {
        JsonObject requestBody = new JsonObject();
        requestBody.addProperty("model", config.getModel());
        requestBody.addProperty("temperature", config.getTemperature());
        requestBody.addProperty("max_tokens", config.getMaxTokens());
        requestBody.addProperty("stream", stream);
        
        JsonArray messages = new JsonArray();
        
        if (config.getSystemPrompt() != null && !config.getSystemPrompt().isEmpty()) {
            JsonObject systemMessage = new JsonObject();
            systemMessage.addProperty("role", "system");
            systemMessage.addProperty("content", config.getSystemPrompt());
            messages.add(systemMessage);
        }
        
        JsonObject userMessage = new JsonObject();
        userMessage.addProperty("role", "user");
        userMessage.addProperty("content", prompt);
        messages.add(userMessage);
        
        requestBody.add("messages", messages);
        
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
        onError.accept("API Error: " + response.toString());
    }
    
    @Override
    public String[] getAvailableModels() {
        return AVAILABLE_MODELS;
    }
    
    @Override
    public String getDefaultModel() {
        return "grok-beta";
    }
    
    @Override
    public boolean requiresApiKey() {
        return true;
    }
    
    @Override
    public boolean isApiKeyValid(String apiKey) {
        return apiKey != null && apiKey.startsWith("xai-") && apiKey.length() > 20;
    }
}