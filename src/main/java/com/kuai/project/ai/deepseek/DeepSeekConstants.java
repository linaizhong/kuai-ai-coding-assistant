package com.kuai.project.ai.deepseek;

/**
 * Constants for DeepSeek session management
 */
public class DeepSeekConstants {
    
    // Storage
    public static final String DEEPSEEK_DIR = ".ai-deepseek";
    public static final String SESSIONS_DIR = "sessions";
    public static final String SUMMARIES_DIR = "summaries";
    public static final String DECISIONS_DIR = "decisions";
    
    // File names
    public static final String SESSION_FILE = "session.json";
    public static final String SUMMARY_FILE = "summary.md";
    public static final String DECISIONS_FILE = "decisions.json";
    public static final String PROJECT_SUMMARY_FILE = "project_summary.json";
    
    // Token limits
    public static final int MAX_TOKENS = 128000;  // DeepSeek API limit
    public static final int WARNING_THRESHOLD = 100000;  // Warn at ~100K tokens
    public static final int AUTO_SUMMARY_THRESHOLD = 115000;  // Auto-summary at 115K
    
    // Message limits
    public static final int MAX_MESSAGES_PER_MODULE = 500;
    public static final int SUMMARY_MESSAGE_COUNT = 50;  // Messages to include in summary
    
    // UI
    public static final String TOOL_WINDOW_ID = "DeepSeek Sessions";
    public static final String NOTIFICATION_GROUP = "AI.DeepSeek.Session";
    
    // Preferences
    public static final String PREF_AUTO_SUMMARY = "deepseek.auto.summary";
    public static final String PREF_AUTO_SUMMARY_THRESHOLD = "deepseek.auto.summary.threshold";
    public static final String PREF_NOTIFY_TOKEN_LIMIT = "deepseek.notify.token.limit";
    public static final String PREF_STORAGE_PATH = "deepseek.storage.path";
    
    // Default values
    public static final boolean DEFAULT_AUTO_SUMMARY = true;
    public static final int DEFAULT_AUTO_SUMMARY_THRESHOLD = 80;  // percent
    public static final boolean DEFAULT_NOTIFY_TOKEN_LIMIT = true;
    public static final String DEFAULT_STORAGE_PATH = DEEPSEEK_DIR;
}