package com.kuai.project.ai.services;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.intellij.openapi.project.Project;

import java.io.*;
import java.lang.reflect.Type;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Manages conversation history and context for LLM interactions
 * Provides persistence, context building, and conversation retrieval
 */
public class ConversationManager {
    
    private static final String CONVERSATIONS_DIR = ".ai-conversations";
    private static final int MAX_CONTEXT_MESSAGES = 20; // Maximum messages to include in context
    private static final int MAX_CONTEXT_TOKENS = 8000; // Approximate max tokens for context
    
    private final Project project;
    private final String conversationsPath;
    private final Gson gson;
    
    private Conversation currentConversation;
    
    /**
     * Represents a single message in a conversation
     */
    public static class Message {
        private final String role; // "user", "assistant", "system"
        private final String content;
        private final long timestamp;
        private final Map<String, String> metadata;
        
        public Message(String role, String content) {
            this.role = role;
            this.content = content;
            this.timestamp = System.currentTimeMillis();
            this.metadata = new HashMap<>();
        }
        
        public Message(String role, String content, Map<String, String> metadata) {
            this.role = role;
            this.content = content;
            this.timestamp = System.currentTimeMillis();
            this.metadata = metadata != null ? new HashMap<>(metadata) : new HashMap<>();
        }
        
        // Getters
        public String getRole() { return role; }
        public String getContent() { return content; }
        public long getTimestamp() { return timestamp; }
        public Map<String, String> getMetadata() { return metadata; }
        
        public int estimateTokens() {
            // Rough estimation: 1 token ≈ 4 characters
            return (content.length() + role.length()) / 4;
        }
    }
    
    /**
     * Represents a complete conversation session
     */
    public static class Conversation {
        private String id;
        private String title;
        private long createdAt;
        private long updatedAt;
        private List<Message> messages;
        private Map<String, String> metadata;
        
        public Conversation() {
            this.id = UUID.randomUUID().toString();
            this.createdAt = System.currentTimeMillis();
            this.updatedAt = this.createdAt;
            this.messages = new ArrayList<>();
            this.metadata = new HashMap<>();
            this.title = "New Conversation";
        }
        
        public Conversation(String title) {
            this();
            this.title = title;
        }
        
        public void addMessage(Message message) {
            messages.add(message);
            updatedAt = System.currentTimeMillis();
            
            // Auto-generate title from first user message if still default
            if (title.equals("New Conversation") && "user".equals(message.getRole()) 
                && messages.size() <= 2) {
                this.title = generateTitle(message.getContent());
            }
        }
        
        private String generateTitle(String content) {
            String cleaned = content.trim().replaceAll("\\s+", " ");
            if (cleaned.length() > 50) {
                return cleaned.substring(0, 47) + "...";
            }
            return cleaned;
        }
        
        // Getters and setters
        public String getId() { return id; }
        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        public long getCreatedAt() { return createdAt; }
        public long getUpdatedAt() { return updatedAt; }
        public List<Message> getMessages() { return messages; }
        public Map<String, String> getMetadata() { return metadata; }
        
        public String getFormattedDate() {
            LocalDateTime dateTime = LocalDateTime.ofInstant(
                java.time.Instant.ofEpochMilli(updatedAt),
                java.time.ZoneId.systemDefault()
            );
            return dateTime.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        }
    }
    
    public ConversationManager(Project project) {
        this.project = project;
        this.conversationsPath = project.getBasePath() + File.separator + CONVERSATIONS_DIR;
        this.gson = new GsonBuilder().setPrettyPrinting().create();
        
        // Create conversations directory if it doesn't exist
        try {
            Files.createDirectories(Paths.get(conversationsPath));
        } catch (IOException e) {
            System.err.println("Failed to create conversations directory: " + e.getMessage());
        }
    }
    
    /**
     * Start a new conversation
     */
    public Conversation startNewConversation() {
        currentConversation = new Conversation();
        return currentConversation;
    }
    
    /**
     * Start a new conversation with a title
     */
    public Conversation startNewConversation(String title) {
        currentConversation = new Conversation(title);
        return currentConversation;
    }
    
    /**
     * Get current conversation
     */
    public Conversation getCurrentConversation() {
        if (currentConversation == null) {
            currentConversation = new Conversation();
        }
        return currentConversation;
    }
    
    /**
     * Load a specific conversation
     */
    public Conversation loadConversation(String conversationId) throws IOException {
        String filename = conversationId + ".json";
        Path filePath = Paths.get(conversationsPath, filename);
        
        if (!Files.exists(filePath)) {
            throw new IOException("Conversation not found: " + conversationId);
        }
        
        String json = new String(Files.readAllBytes(filePath));
        currentConversation = gson.fromJson(json, Conversation.class);
        return currentConversation;
    }
    
    /**
     * Save current conversation
     */
    public void saveConversation() throws IOException {
        if (currentConversation == null) {
            return;
        }
        saveConversation(currentConversation);
    }
    
    /**
     * Save a specific conversation
     */
    public void saveConversation(Conversation conversation) throws IOException {
        String filename = conversation.getId() + ".json";
        Path filePath = Paths.get(conversationsPath, filename);
        
        String json = gson.toJson(conversation);
        Files.write(filePath, json.getBytes());
    }
    
    /**
     * Delete a conversation
     */
    public void deleteConversation(String conversationId) throws IOException {
        String filename = conversationId + ".json";
        Path filePath = Paths.get(conversationsPath, filename);
        Files.deleteIfExists(filePath);
        
        if (currentConversation != null && currentConversation.getId().equals(conversationId)) {
            currentConversation = null;
        }
    }
    
    /**
     * Get all saved conversations
     */
    public List<Conversation> getAllConversations() {
        List<Conversation> conversations = new ArrayList<>();
        
        try {
            Files.list(Paths.get(conversationsPath))
                .filter(path -> path.toString().endsWith(".json"))
                .forEach(path -> {
                    try {
                        String json = new String(Files.readAllBytes(path));
                        Conversation conv = gson.fromJson(json, Conversation.class);
                        conversations.add(conv);
                    } catch (IOException e) {
                        System.err.println("Failed to load conversation: " + e.getMessage());
                    }
                });
        } catch (IOException e) {
            System.err.println("Failed to list conversations: " + e.getMessage());
        }
        
        // Sort by updated date, most recent first
        conversations.sort((c1, c2) -> Long.compare(c2.getUpdatedAt(), c1.getUpdatedAt()));
        
        return conversations;
    }
    
    /**
     * Add a user message to current conversation
     */
    public void addUserMessage(String content) {
        addUserMessage(content, null);
    }
    
    /**
     * Add a user message with metadata
     */
    public void addUserMessage(String content, Map<String, String> metadata) {
        Message message = new Message("user", content, metadata);
        getCurrentConversation().addMessage(message);
    }
    
    /**
     * Add an assistant message to current conversation
     */
    public void addAssistantMessage(String content) {
        addAssistantMessage(content, null);
    }
    
    /**
     * Add an assistant message with metadata
     */
    public void addAssistantMessage(String content, Map<String, String> metadata) {
        Message message = new Message("assistant", content, metadata);
        getCurrentConversation().addMessage(message);
    }
    
    /**
     * Add a system message to current conversation
     */
    public void addSystemMessage(String content) {
        Message message = new Message("system", content);
        getCurrentConversation().addMessage(message);
    }
    
    /**
     * Build context string for LLM with token limit awareness
     */
    public String buildContextString() {
        return buildContextString(MAX_CONTEXT_MESSAGES, MAX_CONTEXT_TOKENS);
    }
    
    /**
     * Build context string with custom limits
     */
    public String buildContextString(int maxMessages, int maxTokens) {
        Conversation conv = getCurrentConversation();
        if (conv == null || conv.getMessages().isEmpty()) {
            return "";
        }
        
        List<Message> messages = conv.getMessages();
        StringBuilder context = new StringBuilder();
        int tokenCount = 0;
        int messageCount = 0;
        
        // Start from most recent messages and work backwards
        for (int i = messages.size() - 1; i >= 0 && messageCount < maxMessages; i--) {
            Message msg = messages.get(i);
            int msgTokens = msg.estimateTokens();
            
            // Check if adding this message would exceed token limit
            if (tokenCount + msgTokens > maxTokens) {
                break;
            }
            
            // Prepend message (since we're going backwards)
            String messageText = formatMessage(msg);
            context.insert(0, messageText + "\n\n");
            
            tokenCount += msgTokens;
            messageCount++;
        }
        
        return context.toString().trim();
    }
    
    /**
     * Build context as a list of messages (for APIs that accept message arrays)
     */
    public List<Message> buildContextMessages() {
        return buildContextMessages(MAX_CONTEXT_MESSAGES, MAX_CONTEXT_TOKENS);
    }
    
    /**
     * Build context messages with custom limits
     */
    public List<Message> buildContextMessages(int maxMessages, int maxTokens) {
        Conversation conv = getCurrentConversation();
        if (conv == null || conv.getMessages().isEmpty()) {
            return new ArrayList<>();
        }
        
        List<Message> messages = conv.getMessages();
        List<Message> contextMessages = new ArrayList<>();
        int tokenCount = 0;
        
        // Start from most recent and work backwards
        for (int i = messages.size() - 1; i >= 0 && contextMessages.size() < maxMessages; i--) {
            Message msg = messages.get(i);
            int msgTokens = msg.estimateTokens();
            
            if (tokenCount + msgTokens > maxTokens) {
                break;
            }
            
            contextMessages.add(0, msg); // Add at beginning to maintain order
            tokenCount += msgTokens;
        }
        
        return contextMessages;
    }
    
    /**
     * Format a message for display or context
     */
    private String formatMessage(Message message) {
        String roleLabel;
        switch (message.getRole()) {
            case "user":
                roleLabel = "User";
                break;
            case "assistant":
                roleLabel = "Assistant";
                break;
            case "system":
                roleLabel = "System";
                break;
            default:
                roleLabel = message.getRole();
        }
        
        return String.format("[%s]: %s", roleLabel, message.getContent());
    }
    
    /**
     * Clear current conversation
     */
    public void clearCurrentConversation() {
        if (currentConversation != null) {
            currentConversation.getMessages().clear();
        }
    }
    
    /**
     * Export conversation to markdown format
     */
    public String exportToMarkdown(Conversation conversation) {
        StringBuilder md = new StringBuilder();
        md.append("# ").append(conversation.getTitle()).append("\n\n");
        md.append("**Created:** ").append(conversation.getFormattedDate()).append("\n\n");
        md.append("---\n\n");
        
        for (Message msg : conversation.getMessages()) {
            String roleHeader;
            switch (msg.getRole()) {
                case "user":
                    roleHeader = "### 👤 User";
                    break;
                case "assistant":
                    roleHeader = "### 🤖 Assistant";
                    break;
                case "system":
                    roleHeader = "### ⚙️ System";
                    break;
                default:
                    roleHeader = "### " + msg.getRole();
            }
            
            md.append(roleHeader).append("\n\n");
            md.append(msg.getContent()).append("\n\n");
            md.append("---\n\n");
        }
        
        return md.toString();
    }
    
    /**
     * Search conversations by content
     */
    public List<Conversation> searchConversations(String query) {
        String lowerQuery = query.toLowerCase();
        return getAllConversations().stream()
            .filter(conv -> {
                // Search in title
                if (conv.getTitle().toLowerCase().contains(lowerQuery)) {
                    return true;
                }
                // Search in message content
                return conv.getMessages().stream()
                    .anyMatch(msg -> msg.getContent().toLowerCase().contains(lowerQuery));
            })
            .collect(Collectors.toList());
    }
    
    /**
     * Get conversation statistics
     */
    public Map<String, Object> getConversationStats(Conversation conversation) {
        Map<String, Object> stats = new HashMap<>();
        
        stats.put("messageCount", conversation.getMessages().size());
        stats.put("userMessages", conversation.getMessages().stream()
            .filter(m -> "user".equals(m.getRole())).count());
        stats.put("assistantMessages", conversation.getMessages().stream()
            .filter(m -> "assistant".equals(m.getRole())).count());
        
        int totalTokens = conversation.getMessages().stream()
            .mapToInt(Message::estimateTokens)
            .sum();
        stats.put("estimatedTokens", totalTokens);
        
        return stats;
    }
}