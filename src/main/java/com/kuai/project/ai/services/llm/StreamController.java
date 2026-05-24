package com.kuai.project.ai.services.llm;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Controller for managing LLM streaming operations
 * Provides pause, resume, and stop functionality
 */
public class StreamController {
    
    public enum State {
        IDLE,
        RUNNING,
        PAUSED,
        STOPPED,
        COMPLETED,
        ERROR
    }
    
    private final AtomicReference<State> state = new AtomicReference<>(State.IDLE);
    private final AtomicBoolean shouldStop = new AtomicBoolean(false);
    private final AtomicBoolean isPaused = new AtomicBoolean(false);
    private final BlockingQueue<String> chunkQueue = new LinkedBlockingQueue<>();
    private Thread streamThread;
    private Thread consumerThread;
    
    private StateChangeListener stateListener;
    
    public interface StateChangeListener {
        void onStateChanged(State oldState, State newState);
    }
    
    /**
     * Start the streaming operation
     */
    public void start() {
        State oldState = state.get();
        state.set(State.RUNNING);
        shouldStop.set(false);
        isPaused.set(false);
        notifyStateChange(oldState, State.RUNNING);
    }
    
    /**
     * Pause the streaming operation
     */
    public void pause() {
        if (state.get() == State.RUNNING) {
            State oldState = state.get();
            isPaused.set(true);
            state.set(State.PAUSED);
            notifyStateChange(oldState, State.PAUSED);
        }
    }
    
    /**
     * Resume the streaming operation
     */
    public void resume() {
        if (state.get() == State.PAUSED) {
            State oldState = state.get();
            isPaused.set(false);
            state.set(State.RUNNING);
            notifyStateChange(oldState, State.RUNNING);
        }
    }
    
    /**
     * Stop the streaming operation
     */
    public void stop() {
        State oldState = state.get();
        shouldStop.set(true);
        isPaused.set(false);
        state.set(State.STOPPED);
        
        // Interrupt threads if they exist
        if (streamThread != null && streamThread.isAlive()) {
            streamThread.interrupt();
        }
        if (consumerThread != null && consumerThread.isAlive()) {
            consumerThread.interrupt();
        }
        
        // Clear the queue
        chunkQueue.clear();
        
        notifyStateChange(oldState, State.STOPPED);
    }
    
    /**
     * Mark as completed
     */
    public void complete() {
        State oldState = state.get();
        if (oldState == State.RUNNING || oldState == State.PAUSED) {
            state.set(State.COMPLETED);
            notifyStateChange(oldState, State.COMPLETED);
        }
    }
    
    /**
     * Mark as error
     */
    public void error() {
        State oldState = state.get();
        state.set(State.ERROR);
        notifyStateChange(oldState, State.ERROR);
    }
    
    /**
     * Check if should stop
     */
    public boolean shouldStop() {
        return shouldStop.get();
    }
    
    /**
     * Check if paused
     */
    public boolean isPaused() {
        return isPaused.get();
    }
    
    /**
     * Get current state
     */
    public State getState() {
        return state.get();
    }
    
    /**
     * Check if streaming is active (running or paused)
     */
    public boolean isActive() {
        State currentState = state.get();
        return currentState == State.RUNNING || currentState == State.PAUSED;
    }
    
    /**
     * Set the stream thread
     */
    public void setStreamThread(Thread thread) {
        this.streamThread = thread;
    }
    
    /**
     * Set the consumer thread
     */
    public void setConsumerThread(Thread thread) {
        this.consumerThread = thread;
    }
    
    /**
     * Add a chunk to the queue
     */
    public void addChunk(String chunk) throws InterruptedException {
        if (!shouldStop.get()) {
            chunkQueue.put(chunk);
        }
    }
    
    /**
     * Get a chunk from the queue (blocking)
     * Returns null if stopped
     */
    public String getChunk() throws InterruptedException {
        while (!shouldStop.get()) {
            // Wait while paused
            while (isPaused.get() && !shouldStop.get()) {
                Thread.sleep(100);
            }
            
            if (shouldStop.get()) {
                return null;
            }
            
            // Try to get a chunk with timeout
            String chunk = chunkQueue.poll(100, TimeUnit.MILLISECONDS);
            if (chunk != null) {
                return chunk;
            }
        }
        return null;
    }
    
    /**
     * Check if queue has chunks
     */
    public boolean hasChunks() {
        return !chunkQueue.isEmpty();
    }
    
    /**
     * Set state change listener
     */
    public void setStateListener(StateChangeListener listener) {
        this.stateListener = listener;
    }
    
    /**
     * Notify state change
     */
    private void notifyStateChange(State oldState, State newState) {
        if (stateListener != null && oldState != newState) {
            stateListener.onStateChanged(oldState, newState);
        }
    }
    
    /**
     * Reset the controller
     */
    public void reset() {
        shouldStop.set(false);
        isPaused.set(false);
        chunkQueue.clear();
        streamThread = null;
        consumerThread = null;
        state.set(State.IDLE);
    }
}