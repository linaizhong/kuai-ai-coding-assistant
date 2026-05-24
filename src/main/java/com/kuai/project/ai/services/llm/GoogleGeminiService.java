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
 * Google Gemini API integration
 * Supports: Gemini Pro, Gemini Pro Vision
 */
public class GoogleGeminiService implements LLMService {
    
    private static final String[] AVAILABLE_MODELS = {
        "gemini-2.0-flash-exp",
        "gemini-1.5-pro-latest",
        "gemini-1.5-pro",
        "gemini-1.5-flash",
        "gemini-1.0-pro"
    };
    
    private final String apiKey;
    private final String baseUrl;
    
    public GoogleGeminiService(String apiKey) {
        this(apiKey, Provider.GOOGLE.getDefaultBaseUrl());
    }
    
    public GoogleGeminiService(String apiKey, String baseUrl) {
        this.apiKey = apiKey;
        this.baseUrl = baseUrl;
    }
    
    @Override
    public Provider getProvider() {
        return Provider.GOOGLE;
    }
    
    @Override
    public void checkConnection(Consumer<Boolean> onSuccess, Consumer<String> onError) {
        RequestConfig testConfig = new RequestConfig(getDefaultModel())
            .maxTokens(10)
            .stream(false);
        
        generate("Hi", testConfig,
            response -> onSuccess.accept(true),
            error -> onError.accept(error)
        );
    }
    
    @Override
    public void generateStream(String prompt, RequestConfig config, Consumer<String> onChunk, 
                               Runnable onComplete, Consumer<String> onError) {
        new Thread(() -> {
            try {
                String endpoint = String.format("%s/models/%s:streamGenerateContent?key=%s", 
                    baseUrl, config.getModel(), apiKey);
                URL url = new URL(endpoint);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setDoOutput(true);
                
                JsonObject requestBody = buildRequestBody(prompt, config);
                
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
                            if (json.has("candidates")) {
                                JsonArray candidates = json.getAsJsonArray("candidates");
                                if (candidates.size() > 0) {
                                    JsonObject candidate = candidates.get(0).getAsJsonObject();
                                    if (candidate.has("content")) {
                                        JsonObject content = candidate.getAsJsonObject("content");
                                        JsonArray parts = content.getAsJsonArray("parts");
                                        if (parts != null && parts.size() > 0) {
                                            String text = parts.get(0).getAsJsonObject()
                                                .get("text").getAsString();
                                            onChunk.accept(text);
                                        }
                                    }
                                }
                            }
                        } catch (Exception e) {
                            // Skip invalid lines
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
                String endpoint = String.format("%s/models/%s:generateContent?key=%s", 
                    baseUrl, config.getModel(), apiKey);
                URL url = new URL(endpoint);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setDoOutput(true);
                
                JsonObject requestBody = buildRequestBody(prompt, config);
                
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
                    JsonArray candidates = json.getAsJsonArray("candidates");
                    if (candidates != null && candidates.size() > 0) {
                        JsonObject candidate = candidates.get(0).getAsJsonObject();
                        JsonObject content = candidate.getAsJsonObject("content");
                        JsonArray parts = content.getAsJsonArray("parts");
                        String text = parts.get(0).getAsJsonObject().get("text").getAsString();
                        onSuccess.accept(text);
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
    
    private JsonObject buildRequestBody(String prompt, RequestConfig config) {
        JsonObject requestBody = new JsonObject();
        
        // Build contents array
        JsonArray contents = new JsonArray();
        JsonObject message = new JsonObject();
        message.addProperty("role", "user");
        
        JsonArray parts = new JsonArray();
        JsonObject part = new JsonObject();
        
        // Add system prompt if provided
        String fullPrompt = prompt;
        if (config.getSystemPrompt() != null && !config.getSystemPrompt().isEmpty()) {
            fullPrompt = config.getSystemPrompt() + "\n\n" + prompt;
        }
        
        part.addProperty("text", fullPrompt);
        parts.add(part);
        message.add("parts", parts);
        contents.add(message);
        
        requestBody.add("contents", contents);
        
        // Generation config
        JsonObject genConfig = new JsonObject();
        genConfig.addProperty("temperature", config.getTemperature());
        genConfig.addProperty("maxOutputTokens", config.getMaxTokens());
        requestBody.add("generationConfig", genConfig);
        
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
        return "gemini-1.5-pro";
    }
    
    @Override
    public boolean requiresApiKey() {
        return true;
    }
    
    @Override
    public boolean isApiKeyValid(String apiKey) {
        return apiKey != null && apiKey.length() > 20;
    }
}