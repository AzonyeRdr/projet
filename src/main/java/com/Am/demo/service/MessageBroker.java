package com.Am.demo.service;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;

/** Petit broker en mémoire pour publier et consulter des messages applicatifs. */
public final class MessageBroker {
    private static final MessageBroker INSTANCE = new MessageBroker();
    private final Queue<Message> messages = new ArrayDeque<>();

    private MessageBroker() {
        publish("system", "Broker de messages démarré");
    }

    public static MessageBroker getInstance() {
        return INSTANCE;
    }

    public synchronized void publish(String topic, String content) {
        if (topic == null || topic.isBlank() || content == null || content.isBlank()) {
            throw new IllegalArgumentException("Le sujet et le contenu du message sont requis.");
        }
        
        messages.offer(new Message(topic.trim(), content.trim(), Instant.now()));
        while (messages.size() > 20) {
            messages.poll();
        }
    }

    /** Retire et renvoie le prochain message de la file, ou null si elle est vide. */
    public synchronized Message poll() {
        return messages.poll();
    }

    /** Renvoie un instantané FIFO sans retirer les messages de la file. */
    public synchronized List<Message> getRecentMessages() {
        return new ArrayList<>(messages);
    }

    public record Message(String topic, String content, Instant publishedAt) {
    }
}
