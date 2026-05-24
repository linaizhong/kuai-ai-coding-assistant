package com.kuai.project.ai.ui;

import com.kuai.project.ai.services.llm.StreamController;

/**
 * Helper class to simplify setting up ResponsePanel and EnhancedResponsePanel
 * with StreamController support
 */
public class StreamControlHelper {
    
    /**
     * Configure ResponsePanel with request and stop handling
     */
    public static void setupResponsePanel(
            ResponsePanel panel,
            RequestHandler handler,
            StreamController controller) {
        
        panel.setRequestListener((requestText, includeContext, includeChatContext) -> {
            handler.onRequest(requestText, includeContext, includeChatContext, controller);
        });
    }
    
    /**
     * Configure EnhancedResponsePanel with request and stop handling
     */
    public static void setupEnhancedResponsePanel(
            EnhancedResponsePanel panel,
            RequestHandler handler,
            StreamController controller) {
        
        panel.setRequestListener((requestText, includeContext) -> {
            handler.onRequest(requestText, includeContext, false, controller);
        });
    }
    
    /**
     * Simple interface combining request and stop handling
     */
    public interface RequestHandler {
        void onRequest(String requestText, boolean includeContext, boolean includeChatContext, StreamController controller);
        void onStop(StreamController controller);
    }
    
    /**
     * Create a simple handler with default stop behavior
     */
    public static RequestHandler createSimpleHandler(SimpleRequestCallback callback) {
        return new RequestHandler() {
            @Override
            public void onRequest(String requestText, boolean includeContext, boolean includeChatContext, StreamController controller) {
                callback.onRequest(requestText, includeContext, includeChatContext);
            }
            
            @Override
            public void onStop(StreamController controller) {
                // Controller already handles stop, just log
                System.out.println("Stream stopped by user");
            }
        };
    }
    
    /**
     * Simple callback for just handling requests
     */
    public interface SimpleRequestCallback {
        void onRequest(String requestText, boolean includeContext, boolean includeChatContext);
    }
}