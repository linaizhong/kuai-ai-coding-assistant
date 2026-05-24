package com.kuai.project.ai.ui;

import com.intellij.openapi.project.Project;
import com.intellij.ui.components.*;
import com.kuai.project.ai.services.ConversationManager;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;

/**
 * Panel for managing and displaying conversation history
 * Now without duplicate header (header moved to parent panel)
 */
public class ConversationPanel extends JPanel {
    
    private final Project project;
    private final ConversationManager conversationManager;
    private final JList<ConversationManager.Conversation> conversationList;
    private final DefaultListModel<ConversationManager.Conversation> listModel;
    private ConversationSelectionListener selectionListener;
    
    public interface ConversationSelectionListener {
        void onConversationSelected(ConversationManager.Conversation conversation);
        void onNewConversation(String title);
    }
    
    public ConversationPanel(Project project) {
        this.project = project;
        this.conversationManager = new ConversationManager(project);
        this.listModel = new DefaultListModel<>();
        this.conversationList = new JList<>(listModel);
        
        setLayout(new BorderLayout());
        initComponents();
        loadConversations();
    }
    
    private void initComponents() {
        // REMOVED: Header panel with title and new button - now handled by parent
        
        // Configure conversation list
        conversationList.setCellRenderer(new ConversationCellRenderer());
        conversationList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        conversationList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && selectionListener != null) {
                ConversationManager.Conversation selected = conversationList.getSelectedValue();
                if (selected != null) {
                    try {
                        conversationManager.loadConversation(selected.getId());
                        selectionListener.onConversationSelected(selected);
                    } catch (Exception ex) {
                        JOptionPane.showMessageDialog(this,
                            "Failed to load conversation: " + ex.getMessage(),
                            "Error", JOptionPane.ERROR_MESSAGE);
                    }
                }
            }
        });
        
        // Add context menu
        JPopupMenu contextMenu = createContextMenu();
        conversationList.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (SwingUtilities.isRightMouseButton(e)) {
                    int index = conversationList.locationToIndex(e.getPoint());
                    conversationList.setSelectedIndex(index);
                    contextMenu.show(conversationList, e.getX(), e.getY());
                }
            }
        });
        
        JBScrollPane scrollPane = new JBScrollPane(conversationList);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        
        // Search panel
        JPanel searchPanel = new JPanel(new BorderLayout(5, 0));
        searchPanel.setBorder(new EmptyBorder(5, 0, 0, 0));
        
        JTextField searchField = new JTextField();
        searchField.putClientProperty("JTextField.placeholderText", "Search conversations...");
        searchField.addActionListener(e -> searchConversations(searchField.getText()));
        
        JButton searchButton = new JButton("🔍");
        searchButton.addActionListener(e -> searchConversations(searchField.getText()));
        
        searchPanel.add(searchField, BorderLayout.CENTER);
        searchPanel.add(searchButton, BorderLayout.EAST);
        
        // Assemble panel (no header now)
        add(scrollPane, BorderLayout.CENTER);
        add(searchPanel, BorderLayout.SOUTH);
    }
    
    private JPopupMenu createContextMenu() {
        JPopupMenu menu = new JPopupMenu();
        
        JMenuItem openItem = new JMenuItem("Open");
        openItem.addActionListener(e -> {
            ConversationManager.Conversation selected = conversationList.getSelectedValue();
            if (selected != null && selectionListener != null) {
                try {
                    conversationManager.loadConversation(selected.getId());
                    selectionListener.onConversationSelected(selected);
                } catch (Exception ex) {
                    showError("Failed to load conversation", ex);
                }
            }
        });
        
        JMenuItem renameItem = new JMenuItem("Rename");
        renameItem.addActionListener(e -> renameConversation());
        
        JMenuItem exportItem = new JMenuItem("Export to Markdown");
        exportItem.addActionListener(e -> exportConversation());
        
        JMenuItem deleteItem = new JMenuItem("Delete");
        deleteItem.addActionListener(e -> deleteConversation());
        
        menu.add(openItem);
        menu.add(renameItem);
        menu.addSeparator();
        menu.add(exportItem);
        menu.addSeparator();
        menu.add(deleteItem);
        
        return menu;
    }
    
    private void createNewConversation() {
        String title = JOptionPane.showInputDialog(this, 
            "Enter conversation title:", 
            "New Conversation", 
            JOptionPane.PLAIN_MESSAGE);
        
        if (title != null && !title.trim().isEmpty()) {
            if (selectionListener != null) {
                selectionListener.onNewConversation(title.trim());
            }
            loadConversations();
        }
    }
    
    private void renameConversation() {
        ConversationManager.Conversation selected = conversationList.getSelectedValue();
        if (selected == null) return;
        
        String newTitle = JOptionPane.showInputDialog(this,
            "Enter new title:",
            selected.getTitle());
        
        if (newTitle != null && !newTitle.trim().isEmpty()) {
            selected.setTitle(newTitle.trim());
            try {
                conversationManager.saveConversation(selected);
                loadConversations();
            } catch (Exception ex) {
                showError("Failed to rename conversation", ex);
            }
        }
    }
    
    private void exportConversation() {
        ConversationManager.Conversation selected = conversationList.getSelectedValue();
        if (selected == null) return;
        
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle("Export Conversation");
        fileChooser.setSelectedFile(new java.io.File(
            selected.getTitle().replaceAll("[^a-zA-Z0-9.-]", "_") + ".md"));
        
        if (fileChooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            try {
                String markdown = conversationManager.exportToMarkdown(selected);
                java.nio.file.Files.write(
                    fileChooser.getSelectedFile().toPath(),
                    markdown.getBytes()
                );
                JOptionPane.showMessageDialog(this,
                    "Conversation exported successfully!",
                    "Success", JOptionPane.INFORMATION_MESSAGE);
            } catch (Exception ex) {
                showError("Failed to export conversation", ex);
            }
        }
    }
    
    private void deleteConversation() {
        ConversationManager.Conversation selected = conversationList.getSelectedValue();
        if (selected == null) return;
        
        int result = JOptionPane.showConfirmDialog(this,
            "Are you sure you want to delete this conversation?\nThis action cannot be undone.",
            "Confirm Delete",
            JOptionPane.YES_NO_OPTION,
            JOptionPane.WARNING_MESSAGE);
        
        if (result == JOptionPane.YES_OPTION) {
            try {
                conversationManager.deleteConversation(selected.getId());
                loadConversations();
            } catch (Exception ex) {
                showError("Failed to delete conversation", ex);
            }
        }
    }
    
    private void searchConversations(String query) {
        if (query == null || query.trim().isEmpty()) {
            loadConversations();
            return;
        }
        
        List<ConversationManager.Conversation> results = 
            conversationManager.searchConversations(query.trim());
        
        listModel.clear();
        for (ConversationManager.Conversation conv : results) {
            listModel.addElement(conv);
        }
    }
    
    public void loadConversations() {
        listModel.clear();
        List<ConversationManager.Conversation> conversations = 
            conversationManager.getAllConversations();
        
        for (ConversationManager.Conversation conv : conversations) {
            listModel.addElement(conv);
        }
    }
    
    public void setSelectionListener(ConversationSelectionListener listener) {
        this.selectionListener = listener;
    }
    
    public ConversationManager getConversationManager() {
        return conversationManager;
    }
    
    private void showError(String message, Exception ex) {
        JOptionPane.showMessageDialog(this,
            message + "\n" + ex.getMessage(),
            "Error", JOptionPane.ERROR_MESSAGE);
    }
    
    /**
     * Custom cell renderer for conversation list
     */
    private static class ConversationCellRenderer extends JPanel implements ListCellRenderer<ConversationManager.Conversation> {
        private final JLabel titleLabel;
        private final JLabel dateLabel;
        private final JLabel statsLabel;
        
        public ConversationCellRenderer() {
            setLayout(new BorderLayout(10, 5));
            setBorder(new EmptyBorder(8, 10, 8, 10));
            
            titleLabel = new JLabel();
            titleLabel.setFont(titleLabel.getFont().deriveFont(Font.BOLD));
            
            dateLabel = new JLabel();
            dateLabel.setFont(dateLabel.getFont().deriveFont(10f));
            dateLabel.setForeground(Color.GRAY);
            
            statsLabel = new JLabel();
            statsLabel.setFont(statsLabel.getFont().deriveFont(10f));
            statsLabel.setForeground(Color.GRAY);
            
            JPanel topPanel = new JPanel(new BorderLayout());
            topPanel.setOpaque(false);
            topPanel.add(titleLabel, BorderLayout.WEST);
            topPanel.add(dateLabel, BorderLayout.EAST);
            
            add(topPanel, BorderLayout.NORTH);
            add(statsLabel, BorderLayout.SOUTH);
        }
        
        @Override
        public Component getListCellRendererComponent(
                JList<? extends ConversationManager.Conversation> list,
                ConversationManager.Conversation conversation,
                int index,
                boolean isSelected,
                boolean cellHasFocus) {
            
            titleLabel.setText(conversation.getTitle());
            dateLabel.setText(conversation.getFormattedDate());
            statsLabel.setText(String.format("%d messages", conversation.getMessages().size()));
            
            if (isSelected) {
                setBackground(list.getSelectionBackground());
                titleLabel.setForeground(list.getSelectionForeground());
            } else {
                setBackground(list.getBackground());
                titleLabel.setForeground(list.getForeground());
            }
            
            setOpaque(true);
            return this;
        }
    }
}