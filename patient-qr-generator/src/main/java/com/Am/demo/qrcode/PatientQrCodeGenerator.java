package com.Am.demo.qrcode;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.CountDownLatch;

import javax.imageio.ImageIO;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.common.BitMatrix;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;
import com.rabbitmq.client.DeliverCallback;

/** Consomme RabbitMQ et génère un QR pour chaque événement patient.qr.requested. */
public final class PatientQrCodeGenerator {
    private static final String EXCHANGE = "antecedents.events";
    private static final String QUEUE = "patient.qr.generate";
    private static final String ROUTING_KEY = "patient.qr.requested";
    private static final ObjectMapper JSON = new ObjectMapper();

    private PatientQrCodeGenerator() { }

    public static void main(String[] args) throws Exception {
        Path root = Path.of(config("patient.qr.directory", "PATIENT_QR_DIRECTORY", "./patient-qrcodes"))
                .toAbsolutePath().normalize();
        String historyTemplate = config("patient.historyUrlTemplate", "PATIENT_HISTORY_URL_TEMPLATE",
                "http://localhost:8082/patient.php?idPatient=%d");

        ConnectionFactory factory = new ConnectionFactory();
        factory.setHost(config("rabbitmq.host", "RABBITMQ_HOST", "localhost"));
        factory.setPort(Integer.parseInt(config("rabbitmq.port", "RABBITMQ_PORT", "5672")));
        factory.setUsername(config("rabbitmq.username", "RABBITMQ_USERNAME", "guest"));
        factory.setPassword(config("rabbitmq.password", "RABBITMQ_PASSWORD", "guest"));
        factory.setVirtualHost(config("rabbitmq.vhost", "RABBITMQ_VHOST", "/"));
        factory.setAutomaticRecoveryEnabled(true);
        factory.setNetworkRecoveryInterval(5_000);

        Connection connection = factory.newConnection("patient-qr-generator");
        Channel channel = connection.createChannel();
        channel.exchangeDeclare(EXCHANGE, "direct", true);
        channel.queueDeclare(QUEUE, true, false, false, null);
        channel.queueBind(QUEUE, EXCHANGE, ROUTING_KEY);
        channel.basicQos(1);

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try { channel.close(); } catch (Exception ignored) { }
            try { connection.close(); } catch (Exception ignored) { }
        }));

        DeliverCallback callback = (consumerTag, delivery) -> {
            long tag = delivery.getEnvelope().getDeliveryTag();
            String body = new String(delivery.getBody(), StandardCharsets.UTF_8);
            try {
                JsonNode event = JSON.readTree(body);
                int patientId = event.path("patientId").asInt(0);
                if (patientId <= 0) {
                    System.err.println("Événement QR rejeté (patientId invalide): " + body);
                    channel.basicReject(tag, false);
                    return;
                }
                generate(patientId, root, historyTemplate);
                channel.basicAck(tag, false);
            } catch (IOException | RuntimeException exception) {
                System.err.println("Échec de génération QR, message remis en file: " + exception.getMessage());
                channel.basicNack(tag, false, true);
            }
        };
        channel.basicConsume(QUEUE, false, callback, consumerTag -> { });
        System.out.println("Consommateur QR actif. RabbitMQ=" + factory.getHost() + ":" + factory.getPort()
                + ", file=" + QUEUE + ", répertoire=" + root);
        new CountDownLatch(1).await();
    }

    static void generate(int patientId, Path root, String historyTemplate) throws IOException {
        Path directory = root.resolve("patient").resolve(Integer.toString(patientId)).resolve("qrcode");
        Path target = directory.resolve(patientId + "-qrcode.jpeg");
        Path payloadFile = directory.resolve(patientId + "-qrcode.url");
        String payload = historyTemplate.formatted(patientId);
        if (Files.isRegularFile(target) && Files.isRegularFile(payloadFile)
                && payload.equals(Files.readString(payloadFile))) {
            System.out.println("QR déjà à jour pour le patient " + patientId);
            return;
        }
        Files.createDirectories(directory);
        try {
            BitMatrix matrix = new MultiFormatWriter().encode(payload, BarcodeFormat.QR_CODE, 400, 400,
                    Map.of(EncodeHintType.CHARACTER_SET, "UTF-8", EncodeHintType.MARGIN, 2));
            BufferedImage image = new BufferedImage(matrix.getWidth(), matrix.getHeight(), BufferedImage.TYPE_INT_RGB);
            for (int y = 0; y < matrix.getHeight(); y++)
                for (int x = 0; x < matrix.getWidth(); x++)
                    image.setRGB(x, y, matrix.get(x, y) ? 0x000000 : 0xFFFFFF);
            if (!ImageIO.write(image, "jpeg", target.toFile()))
                throw new IOException("Aucun encodeur JPEG disponible.");
            Files.writeString(payloadFile, payload);
            System.out.println("QR créé pour le patient " + patientId + ": " + target);
        } catch (com.google.zxing.WriterException exception) {
            throw new IOException("Impossible d'encoder le QR.", exception);
        }
    }

    private static String config(String property, String env, String fallback) {
        String value = System.getProperty(property);
        if (value == null || value.isBlank()) value = System.getenv(env);
        return value == null || value.isBlank() ? fallback : value.trim();
    }
}
