package com.Am.demo.cli;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Locale;

import com.Am.demo.model.Role;
import com.Am.demo.model.Utilisateur;
import com.Am.demo.service.auth.Authservice;

import mg.nathafw.database.DatabaseConfig;
import mg.nathafw.database.DatabaseManager;

/** Creates a doctor account for first-time or administrative setup. */
public final class CreateDoctor {
    private CreateDoctor() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 4) {
            System.err.println("Usage: CreateDoctor <email> <prenom> <nom> <mot-de-passe>");
            System.exit(2);
        }

        String email = args[0].trim().toLowerCase(Locale.ROOT);
        String prenom = args[1].trim();
        String nom = args[2].trim();
        String password = args[3];
        if (!email.matches("(?i)^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
                || prenom.isBlank() || nom.isBlank() || password.length() < 8) {
            throw new IllegalArgumentException("Email, prénom, nom et mot de passe valide (8 caractères minimum) requis.");
        }

        String url = property("db.url", "DB_URL", "jdbc:postgresql://localhost:5432/am");
        String username = property("db.username", "DB_USERNAME", "postgres");
        String dbPassword = property("db.password", "DB_PASSWORD", "postgres");
        String driver = property("db.driver", "DB_DRIVER", "org.postgresql.Driver");
        DatabaseManager database = new DatabaseManager(new DatabaseConfig(url, username, dbPassword, driver));

        Authservice auth = new Authservice();
        if (auth.emailExists(database, email)) {
            throw new IllegalArgumentException("Un compte utilise déjà cette adresse email.");
        }

        Role doctorRole = null;
        try (Connection connection = database.getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "SELECT id, libelle FROM role WHERE LOWER(libelle) = 'medecin'");
                ResultSet result = statement.executeQuery()) {
            if (result.next()) {
                doctorRole = new Role();
                doctorRole.setId(result.getInt("id"));
                doctorRole.setLibelle(result.getString("libelle"));
            }
        }
        if (doctorRole == null) {
            throw new IllegalStateException("Rôle medecin introuvable : exécute d'abord le script SQL d'initialisation.");
        }

        Utilisateur doctor = new Utilisateur(nom, prenom);
        doctor.setEmail(email);
        doctor.setRole(doctorRole);
        auth.register(database, doctor, password);
        System.out.println("Compte médecin créé : " + email + " (id " + doctor.getId() + ")");
    }

    private static String property(String propertyName, String envName, String fallback) {
        String value = System.getProperty(propertyName);
        if (value == null || value.isBlank()) {
            value = System.getenv(envName);
        }
        return value == null || value.isBlank() ? fallback : value;
    }
}
