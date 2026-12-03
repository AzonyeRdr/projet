package com.Am.demo.util;

public final class PatientQrUrl {
    private PatientQrUrl() {
    }

    public static String build(String cdnBaseUrl, int patientId) {
        if (cdnBaseUrl == null || cdnBaseUrl.isBlank() || patientId <= 0) {
            throw new IllegalArgumentException("URL CDN et identifiant patient valides requis");
        }
        String base = cdnBaseUrl.trim().replaceAll("/+$", "");
        return base + "/patient/" + patientId + "/qrcode/" + patientId + "-qrcode.jpeg";
    }
}
