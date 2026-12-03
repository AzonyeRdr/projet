package com.Am.demo.qrcode;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import javax.imageio.ImageIO;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.common.BitMatrix;

/** Polls the patients API and creates a missing QR JPEG for each patient. */
public final class PatientQrCodeGenerator {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10)).build();

    private PatientQrCodeGenerator() {
    }

    public static void main(String[] args) throws Exception {
        URI getAllUrl = URI.create(config("patient.api.getAllUrl", "PATIENT_API_GET_ALL_URL",
                "http://localhost:8080/Am/api/patients"));

        String findByIdTemplate = config("patient.api.findByIdUrlTemplate", "PATIENT_API_FIND_BY_ID_URL_TEMPLATE",
                "http://localhost:8080/Am/api/patient?idUtilisateur=%d");

        Path root = Path.of(config("patient.qr.directory", "", "./patient-qrcodes"))
                .toAbsolutePath().normalize();

        long interval = Long.parseLong(config("patient.qr.intervalSeconds", "PATIENT_QR_INTERVAL_SECONDS", "30"));
        if (interval < 1)
            throw new IllegalArgumentException("L'intervalle doit être supérieur à zéro.");

        System.out.println("Générateur de QR actif. API=" + getAllUrl + ", répertoire=" + root
                + ", intervalle=" + interval + "s. Arrêt avec Ctrl+C.");

        while (!Thread.currentThread().isInterrupted()) {
            try {
                int generated = fetchPatients(getAllUrl).stream()
                        .mapToInt(patient -> ensureQr(patient, root, findByIdTemplate)).sum();
                System.out.println("Scan terminé : " + generated + " QR code(s) généré(s).");
            } catch (Exception exception) {
                System.err.println("Échec du scan API : " + exception.getMessage());
            }
            TimeUnit.SECONDS.sleep(interval);
        }
    }

    private static List<Map<String, Object>> fetchPatients(URI endpoint) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(30))
                .header("Accept", "application/json").GET().build();
        HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IOException("GET " + endpoint + " a retourné HTTP " + response.statusCode());
        }
        return JSON.readValue(response.body(), new TypeReference<List<Map<String, Object>>>() {
        });
    }

    private static int ensureQr(Map<String, Object> patient, Path root, String findByIdTemplate) {
        try {
            Object rawId = patient.get("idUtilisateur");
            if (rawId == null)
                throw new IllegalArgumentException("idUtilisateur manquant dans la réponse API");
            int id = rawId instanceof Number number ? number.intValue() : Integer.parseInt(rawId.toString());
            if (id <= 0)
                throw new IllegalArgumentException("Identifiant patient invalide: " + id);

            Path directory = root.resolve("patient").resolve(Integer.toString(id)).resolve("qrcode");
            Path target = directory.resolve(id + "-qrcode.jpeg");
            if (Files.isRegularFile(target))
                return 0;
            Files.createDirectories(directory);

            String payload = findByIdTemplate.formatted(id);
            BitMatrix matrix = new MultiFormatWriter().encode(payload, BarcodeFormat.QR_CODE, 400, 400,
                    Map.of(EncodeHintType.CHARACTER_SET, "UTF-8", EncodeHintType.MARGIN, 2));
            BufferedImage image = new BufferedImage(matrix.getWidth(), matrix.getHeight(), BufferedImage.TYPE_INT_RGB);
            for (int y = 0; y < matrix.getHeight(); y++) {
                for (int x = 0; x < matrix.getWidth(); x++) {
                    image.setRGB(x, y, matrix.get(x, y) ? 0x000000 : 0xFFFFFF);
                }
            }
            if (!ImageIO.write(image, "jpeg", target.toFile())) {
                throw new IOException("Aucun encodeur JPEG n'est disponible");
            }
            System.out.println("QR créé pour patient " + id + " : " + target);
            return 1;
        } catch (Exception exception) {
            System.err.println("Impossible de générer le QR (" + patient.get("idUtilisateur") + "): "
                    + exception.getMessage());
            return 0;
        }
    }

    private static String config(String property, String env, String fallback) {
        String value = System.getProperty(property);
        if (value == null || value.isBlank())
            value = System.getenv(env);
        return value == null || value.isBlank() ? fallback : value.trim();
    }
}
