package com.Am.demo.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.TimeoutException;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;

/** Façade RabbitMQ utilisée pour diffuser les événements de l'application. */
public final class MessageBroker implements AutoCloseable {
    public static final String EXCHANGE = "antecedents.events";
    public static final String QR_QUEUE = "patient.qr.generate";
    public static final String QR_ROUTING_KEY = "patient.qr.requested";

    private static final MessageBroker INSTANCE = new MessageBroker();
    private static final ObjectMapper JSON = new ObjectMapper();
    private final Queue<Message> recentMessages = new ArrayDeque<>();
    private Connection connection;
    private Channel channel;

    private MessageBroker() { remember("system", "Client RabbitMQ initialisé"); }

    public static MessageBroker getInstance() { return INSTANCE; }

    public synchronized void publish(String topic, String content) {
        if (blank(topic) || blank(content))
            throw new IllegalArgumentException("Le sujet et le contenu du message sont requis.");
        try {
            ensureConnected();
            AMQP.BasicProperties properties = new AMQP.BasicProperties.Builder()
                    .contentType("application/json").contentEncoding("UTF-8")
                    .deliveryMode(2).timestamp(java.util.Date.from(Instant.now())).build();
            channel.basicPublish(EXCHANGE, topic.trim(), true, properties,
                    content.trim().getBytes(StandardCharsets.UTF_8));
            remember(topic.trim(), content.trim());
        } catch (IOException | TimeoutException exception) {
            closeQuietly();
            throw new IllegalStateException("RabbitMQ est indisponible: " + exception.getMessage(), exception);
        }
    }

    public void requestPatientQr(int patientId) {
        if (patientId <= 0) throw new IllegalArgumentException("Identifiant patient invalide.");
        try {
            publish(QR_ROUTING_KEY, JSON.writeValueAsString(
                    new PatientQrRequested(patientId, Instant.now().toString())));
        } catch (IOException exception) {
            throw new IllegalStateException("Impossible de sérialiser l'événement QR.", exception);
        }
    }

    public synchronized List<Message> getRecentMessages() { return new ArrayList<>(recentMessages); }
    public synchronized boolean isConnected() {
        return connection != null && connection.isOpen() && channel != null && channel.isOpen();
    }

    private void ensureConnected() throws IOException, TimeoutException {
        if (isConnected()) return;
        ConnectionFactory factory = new ConnectionFactory();
        factory.setHost(config("rabbitmq.host", "RABBITMQ_HOST", "localhost"));
        factory.setPort(Integer.parseInt(config("rabbitmq.port", "RABBITMQ_PORT", "5672")));
        factory.setUsername(config("rabbitmq.username", "RABBITMQ_USERNAME", "guest"));
        factory.setPassword(config("rabbitmq.password", "RABBITMQ_PASSWORD", "guest"));
        factory.setVirtualHost(config("rabbitmq.vhost", "RABBITMQ_VHOST", "/"));
        factory.setAutomaticRecoveryEnabled(true);
        factory.setNetworkRecoveryInterval(5_000);
        connection = factory.newConnection("antecedents-medical-web");
        channel = connection.createChannel();
        channel.exchangeDeclare(EXCHANGE, "direct", true);
        channel.queueDeclare(QR_QUEUE, true, false, false, null);
        channel.queueBind(QR_QUEUE, EXCHANGE, QR_ROUTING_KEY);
    }

    private synchronized void remember(String topic, String content) {
        recentMessages.offer(new Message(topic, content, Instant.now()));
        while (recentMessages.size() > 20) recentMessages.poll();
    }

    @Override public synchronized void close() { closeQuietly(); }
    private void closeQuietly() {
        try { if (channel != null) channel.close(); } catch (Exception ignored) { }
        try { if (connection != null) connection.close(); } catch (Exception ignored) { }
        channel = null; connection = null;
    }

    private static String config(String property, String env, String fallback) {
        String value = System.getProperty(property);
        if (blank(value)) value = System.getenv(env);
        return blank(value) ? fallback : value.trim();
    }
    private static boolean blank(String value) { return value == null || value.isBlank(); }

    public record Message(String topic, String content, Instant publishedAt) { }
    public record PatientQrRequested(int patientId, String requestedAt) { }
}
