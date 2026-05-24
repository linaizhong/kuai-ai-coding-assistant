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
 * Anthropic API integration for Claude models
 * Supports: Claude 3 Opus, Claude 3.5 Sonnet, Claude 3 Haiku
 */
public class AnthropicService implements LLMService {
    
    private static final String ANTHROPIC_VERSION = "2023-06-01";
    
    private static final String[] AVAILABLE_MODELS = {
        "claude-3-5-sonnet-20241022",
        "claude-3-opus-20240229",
        "claude-3-sonnet-20240229",
        "claude-3-haiku-20240307",
        "claude-2.1",
        "claude-2.0"
    };
    
    private final String apiKey;
    private final String baseUrl;
    
    public AnthropicService(String apiKey) {
        this(apiKey, Provider.ANTHROPIC.getDefaultBaseUrl());
    }
    
    public AnthropicService(String apiKey, String baseUrl) {
        this.apiKey = apiKey;
        this.baseUrl = baseUrl;
    }
    
    @Override
    public Provider getProvider() {
        return Provider.ANTHROPIC;
    }
    
    @Override
    public void checkConnection(Consumer<Boolean> onSuccess, Consumer<String> onError) {
        // Test with a minimal request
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
                URL url = new URL(baseUrl + "/messages");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("x-api-key", apiKey);
                conn.setRequestProperty("anthropic-version", ANTHROPIC_VERSION);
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
                            
                            try {
                                JsonObject json = JsonParser.parseString(data).getAsJsonObject();
                                String type = json.get("type").getAsString();
                                
                                if ("content_block_delta".equals(type)) {
                                    JsonObject delta = json.getAsJsonObject("delta");
                                    if (delta.has("text")) {
                                        String text = delta.get("text").getAsString();
                                        onChunk.accept(text);
                                    }
                                } else if ("message_stop".equals(type)) {
                                    break;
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
                URL url = new URL(baseUrl + "/messages");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("x-api-key", apiKey);
                conn.setRequestProperty("anthropic-version", ANTHROPIC_VERSION);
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
                    JsonArray content = json.getAsJsonArray("content");
                    if (content != null && content.size() > 0) {
                        String text = content.get(0).getAsJsonObject().get("text").getAsString();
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
    
    private JsonObject buildRequestBody(String prompt, RequestConfig config, boolean stream) {
        JsonObject requestBody = new JsonObject();
        requestBody.addProperty("model", config.getModel());
        requestBody.addProperty("max_tokens", config.getMaxTokens());
        requestBody.addProperty("temperature", config.getTemperature());
        requestBody.addProperty("stream", stream);
        
        // Add system prompt if provided
        if (config.getSystemPrompt() != null && !config.getSystemPrompt().isEmpty()) {
            requestBody.addProperty("system", config.getSystemPrompt());
        }
        
        // Build messages array
        JsonArray messages = new JsonArray();
        JsonObject message = new JsonObject();
        message.addProperty("role", "user");
        
        JsonArray contentArray = new JsonArray();
        JsonObject contentObj = new JsonObject();
        contentObj.addProperty("type", "text");
        contentObj.addProperty("text", prompt);
        contentArray.add(contentObj);
        
        message.add("content", contentArray);
        messages.add(message);
        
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
        return "claude-3-5-sonnet-20241022";
    }
    
    @Override
    public boolean requiresApiKey() {
        return true;
    }
    
    @Override
    public boolean isApiKeyValid(String apiKey) {
        return apiKey != null && apiKey.startsWith("sk-ant-") && apiKey.length() > 20;
    }
}