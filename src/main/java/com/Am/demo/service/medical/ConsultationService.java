package com.Am.demo.service.medical;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import com.Am.demo.model.Consultation;
import com.Am.demo.model.Etablissement;
import com.Am.demo.model.Ordonnance;
import com.Am.demo.model.OrdonnanceFille;
import mg.nathafw.database.DatabaseManager;

/** Persistance atomique d'une consultation et de son ordonnance éventuelle. */
public class ConsultationService {
    public int create(DatabaseManager dm, int idMedecin, int idPatient, BigDecimal temperature,
            int bpm, String tension, int idEtablissement, String nouvelEtablissement,
            List<OrdonnanceFille> lignes) throws SQLException {
        if (dm == null || idMedecin <= 0 || idPatient <= 0
                || (idEtablissement <= 0 && blank(nouvelEtablissement)))
            throw new IllegalArgumentException("Médecin, patient et établissement sont obligatoires.");
        if (temperature != null && (temperature.compareTo(new BigDecimal("25")) < 0
                || temperature.compareTo(new BigDecimal("45")) > 0))
            throw new IllegalArgumentException("La température doit être comprise entre 25 et 45 °C.");
        if (bpm < 0 || bpm > 300) throw new IllegalArgumentException("Le BPM doit être compris entre 0 et 300.");

        List<OrdonnanceFille> validLines = lignes == null ? List.of() : lignes.stream()
                .filter(line -> line != null && !blank(line.getMedoc()) && !blank(line.getPosologie())).toList();
        try (Connection connection = dm.getConnection()) {
            boolean oldAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                requireRole(connection, idMedecin, "medecin");
                requireRole(connection, idPatient, "patient");
                if (idEtablissement <= 0)
                    idEtablissement = findOrCreateEtablissement(connection, nouvelEtablissement.trim());
                int ordonnanceId = validLines.isEmpty() ? 0 : insertOrdonnance(connection, idPatient, validLines);
                int consultationId = insertConsultation(connection, idMedecin, idPatient, temperature, bpm,
                        tension, idEtablissement, ordonnanceId);
                connection.commit();
                return consultationId;
            } catch (Exception exception) {
                connection.rollback();
                if (exception instanceof SQLException sql) throw sql;
                throw exception;
            } finally {
                connection.setAutoCommit(oldAutoCommit);
            }
        }
    }

    private int findOrCreateEtablissement(Connection c, String name) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT id FROM etablissement WHERE LOWER(nom)=LOWER(?)")) {
            ps.setString(1, name);
            try (ResultSet rs = ps.executeQuery()) { if (rs.next()) return rs.getInt(1); }
        }
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO etablissement(nom) VALUES (?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, name); ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("Identifiant établissement non généré.");
                return keys.getInt(1);
            }
        }
    }

    public List<Etablissement> listEtablissements(DatabaseManager dm) throws SQLException {
        List<Etablissement> result = new ArrayList<>();
        try (Connection c = dm.getConnection(); PreparedStatement ps = c.prepareStatement(
                "SELECT id, nom FROM etablissement ORDER BY nom"); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Etablissement item = new Etablissement();
                item.setId(rs.getInt("id")); item.setNom(rs.getString("nom")); result.add(item);
            }
        }
        return result;
    }

    public List<Consultation> listConsultations(DatabaseManager dm, int patientId) throws SQLException {
        List<Consultation> result = new ArrayList<>();
        String sql = "SELECT c.*, e.nom etablissementNom, "
                + "CONCAT(m.prenom, ' ', m.nom) medecinNom, CONCAT(p.prenom, ' ', p.nom) patientNom "
                + "FROM consultation c JOIN etablissement e ON e.id=c.idEtablissement "
                + "JOIN utilisateur m ON m.id=c.idMedecin JOIN utilisateur p ON p.id=c.idPatient "
                + "WHERE c.idPatient=? ORDER BY c.dateConsultation DESC";
        try (Connection c = dm.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, patientId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Consultation item = new Consultation();
                    item.setId(rs.getInt("id")); item.setIdMedecin(rs.getInt("idMedecin"));
                    item.setIdPatient(rs.getInt("idPatient")); item.setTemperature(rs.getBigDecimal("temperature"));
                    item.setBpm(rs.getInt("bpm")); item.setTension(rs.getString("tension"));
                    item.setIdEtablissement(rs.getInt("idEtablissement"));
                    item.setIdOrdonnance(rs.getInt("idOrdonnance"));
                    item.setDateConsultation(rs.getTimestamp("dateConsultation"));
                    item.setEtablissementNom(rs.getString("etablissementNom"));
                    item.setMedecinNom(rs.getString("medecinNom")); item.setPatientNom(rs.getString("patientNom"));
                    result.add(item);
                }
            }
        }
        return result;
    }

    public List<Ordonnance> listOrdonnances(DatabaseManager dm, int patientId) throws SQLException {
        List<Ordonnance> result = new ArrayList<>();
        String sql = "SELECT o.id oid, o.date, o.idPatient, f.id fid, f.medoc, f.posologie "
                + "FROM ordonnance o LEFT JOIN ordonnancefille f ON f.idOrdonnance=o.id "
                + "WHERE o.idPatient=? ORDER BY o.date DESC, o.id DESC, f.id";
        try (Connection c = dm.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, patientId);
            try (ResultSet rs = ps.executeQuery()) {
                Ordonnance current = null;
                while (rs.next()) {
                    int id = rs.getInt("oid");
                    if (current == null || current.getId() != id) {
                        current = new Ordonnance(); current.setId(id); current.setDate(rs.getDate("date"));
                        current.setIdPatient(rs.getInt("idPatient")); result.add(current);
                    }
                    if (rs.getObject("fid") != null) {
                        OrdonnanceFille line = new OrdonnanceFille(); line.setId(rs.getInt("fid"));
                        line.setIdOrdonnance(id); line.setMedoc(rs.getString("medoc"));
                        line.setPosologie(rs.getString("posologie")); current.getLignes().add(line);
                    }
                }
            }
        }
        return result;
    }

    private int insertOrdonnance(Connection c, int patientId, List<OrdonnanceFille> lines) throws SQLException {
        int id;
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO ordonnance(date,idPatient) VALUES (?,?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setDate(1, new Date(System.currentTimeMillis())); ps.setInt(2, patientId); ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("Identifiant ordonnance non généré.");
                id = keys.getInt(1);
            }
        }
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO ordonnancefille(idOrdonnance,medoc,posologie) VALUES (?,?,?)")) {
            for (OrdonnanceFille line : lines) {
                ps.setInt(1, id); ps.setString(2, line.getMedoc().trim());
                ps.setString(3, line.getPosologie().trim()); ps.addBatch();
            }
            ps.executeBatch();
        }
        return id;
    }

    private int insertConsultation(Connection c, int doctorId, int patientId, BigDecimal temp, int bpm,
            String tension, int establishmentId, int prescriptionId) throws SQLException {
        String sql = "INSERT INTO consultation(idMedecin,idPatient,temperature,bpm,tension,idEtablissement,idOrdonnance) "
                + "VALUES (?,?,?,?,?,?,?)";
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, doctorId); ps.setInt(2, patientId); ps.setBigDecimal(3, temp);
            if (bpm == 0) ps.setNull(4, java.sql.Types.INTEGER); else ps.setInt(4, bpm);
            ps.setString(5, blank(tension) ? null : tension.trim()); ps.setInt(6, establishmentId);
            if (prescriptionId == 0) ps.setNull(7, java.sql.Types.INTEGER); else ps.setInt(7, prescriptionId);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("Identifiant consultation non généré.");
                return keys.getInt(1);
            }
        }
    }

    private void requireRole(Connection c, int userId, String role) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT 1 FROM utilisateur u JOIN role r ON r.id=u.idRole "
                + "WHERE u.id=? AND LOWER(r.libelle)=?")) {
            ps.setInt(1, userId); ps.setString(2, role);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new IllegalArgumentException("Utilisateur " + role + " invalide.");
            }
        }
    }

    private static boolean blank(String value) { return value == null || value.isBlank(); }
}
