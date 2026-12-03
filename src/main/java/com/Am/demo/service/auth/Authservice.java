package com.Am.demo.service.auth;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Locale;

import com.Am.demo.model.Patient;
import com.Am.demo.model.Role;
import com.Am.demo.model.Utilisateur;
import com.Am.demo.service.patient.Patientservice;
import com.Am.demo.util.Genutil;

import mg.nathafw.database.DatabaseManager;

public class Authservice {
    Patientservice ps = new Patientservice();

    /** Crée un utilisateur et renseigne son identifiant généré. */
    public Utilisateur signIn(DatabaseManager dm, Utilisateur utilisateur) throws Exception {
        if (dm == null || utilisateur == null) {
            throw new IllegalArgumentException("La base et l'utilisateur sont obligatoires");
        }
        if (utilisateur.getRole() == null || utilisateur.getRole().getId() <= 0) {
            throw new IllegalArgumentException("Un rôle valide est obligatoire");
        }
        validateUser(utilisateur, utilisateur.getPasswordHash() == null || utilisateur.getPasswordHash().isBlank());
        utilisateur.setEmail(normalizeEmail(utilisateur.getEmail()));
        if (utilisateur.getPasswordHash() != null && !utilisateur.getPasswordHash().isBlank()) {
            utilisateur.setPasswordHash(PasswordHasher.hash(utilisateur.getPasswordHash()));
        }
        utilisateur.setIdRole(utilisateur.getRole().getId());
        int id = Genutil.create(dm, "utilisateur", utilisateur, "id");
        utilisateur.setId(id);

        if ("patient".equalsIgnoreCase(utilisateur.getRole().getLibelle())) {
            Patient p = new Patient();
            p.setIdUtilisateur(id);

            ps.saveData(dm, p);
        }
        return utilisateur;
    }

    /** Crée un compte à partir d'un mot de passe en clair et le stocke haché. */
    public Utilisateur register(DatabaseManager dm, Utilisateur utilisateur, String password) throws Exception {
        if (utilisateur == null) {
            throw new IllegalArgumentException("L'utilisateur est obligatoire");
        }
        utilisateur.setPasswordHash(password);
        return signIn(dm, utilisateur);
    }

    /** Authentifie par email et mot de passe; retourne null en cas d'échec. */
    public Utilisateur authenticate(DatabaseManager dm, String email, String password) throws Exception {
        if (dm == null || email == null || password == null) {
            return null;
        }
        Utilisateur utilisateur = findByEmail(dm, email);
        if (utilisateur == null || !PasswordHasher.verify(password, utilisateur.getPasswordHash())) {
            return null;
        }
        return utilisateur;
    }

    public Utilisateur findByEmail(DatabaseManager dm, String email) throws SQLException, ReflectiveOperationException {
        if (dm == null || email == null || email.isBlank()) {
            return null;
        }
        Utilisateur utilisateur;
        try (Connection connection = dm.getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "SELECT id, nom, prenom, email, passwordHash, idRole FROM utilisateur WHERE LOWER(email) = ?")) {
            statement.setString(1, normalizeEmail(email));
            try (ResultSet rs = statement.executeQuery()) {
                if (!rs.next()) return null;
                utilisateur = new Utilisateur();
                utilisateur.setId(rs.getInt("id"));
                utilisateur.setNom(rs.getString("nom"));
                utilisateur.setPrenom(rs.getString("prenom"));
                utilisateur.setEmail(rs.getString("email"));
                utilisateur.setPasswordHash(rs.getString("passwordHash"));
                utilisateur.setIdRole(rs.getInt("idRole"));
            }
        }
        if (utilisateur != null) {
            loadRole(dm, utilisateur);
        }
        return utilisateur;
    }

    public boolean emailExists(DatabaseManager dm, String email) throws SQLException {
        String sql = "SELECT 1 FROM utilisateur WHERE LOWER(email) = ?";
        try (Connection connection = dm.getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, normalizeEmail(email));
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next();
            }
        }
    }

    /** Modifie le profil, en conservant le mot de passe si aucun nouveau n'est fourni. */
    public Utilisateur updateAccount(DatabaseManager dm, Utilisateur utilisateur, String newPassword) throws Exception {
        if (dm == null || utilisateur == null || utilisateur.getId() <= 0) {
            throw new IllegalArgumentException("La base et un utilisateur valide sont obligatoires");
        }
        validateUser(utilisateur, false);
        utilisateur.setEmail(normalizeEmail(utilisateur.getEmail()));
        if (newPassword != null && !newPassword.isBlank()) {
            utilisateur.setPasswordHash(PasswordHasher.hash(newPassword));
        } else {
            String sql = "SELECT passwordHash FROM utilisateur WHERE id = ?";
            try (Connection connection = dm.getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setInt(1, utilisateur.getId());
                try (ResultSet rs = statement.executeQuery()) {
                    if (!rs.next()) return null;
                    utilisateur.setPasswordHash(rs.getString(1));
                }
            }
        }
        return update(dm, utilisateur);
    }

    /** Recherche un utilisateur par identifiant. Retourne null s'il est absent. */
    public Utilisateur login(DatabaseManager dm, int id) throws SQLException, ReflectiveOperationException {
        if (dm == null) {
            throw new IllegalArgumentException("La base de données est obligatoire");
        }
        Utilisateur u = Genutil.findById(dm, "utilisateur", "id", id, Utilisateur.class);
        if (u != null) {
            loadRole(dm, u);
        }
        return u;

    }

    /** Enregistre les modifications du compte. */
    public Utilisateur update(DatabaseManager dm, Utilisateur utilisateur) throws Exception {
        if (dm == null || utilisateur == null || utilisateur.getId() <= 0) {
            throw new IllegalArgumentException("La base et un utilisateur valide sont obligatoires");
        }
        int updated = Genutil.update(dm, "utilisateur", "id", utilisateur);
        return updated == 0 ? null : utilisateur;
    }

    public boolean deleteAccount(DatabaseManager dm, int id) throws SQLException {
        if (dm == null || id <= 0) return false;
        try (Connection connection = dm.getConnection()) {
            boolean previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement statement = connection.prepareStatement("DELETE FROM patient WHERE idUtilisateur = ?")) {
                    statement.setInt(1, id);
                    statement.executeUpdate();
                }
                int deleted;
                try (PreparedStatement statement = connection.prepareStatement("DELETE FROM utilisateur WHERE id = ?")) {
                    statement.setInt(1, id);
                    deleted = statement.executeUpdate();
                }
                if (deleted == 0) connection.rollback(); else connection.commit();
                return deleted > 0;
            } catch (SQLException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(previousAutoCommit);
            }
        }
    }

    public List<Role> listRoles(DatabaseManager dm) throws Exception {
        return Genutil.findAll(dm, "role", Role.class);
    }

    public Patient getPatient(DatabaseManager dm, int userId) throws Exception {
        return Genutil.findByColumn(dm, "patient", "idUtilisateur", userId, Patient.class);
    }

    private void loadRole(DatabaseManager dm, Utilisateur utilisateur) throws SQLException {
        String sql = "SELECT r.id, r.libelle FROM role r JOIN utilisateur u ON u.idRole = r.id WHERE u.id = ?";
        try (Connection connection = dm.getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, utilisateur.getId());
            try (ResultSet rs = statement.executeQuery()) {
                if (rs.next()) {
                    Role role = new Role();
                    role.setId(rs.getInt("id"));
                    role.setLibelle(rs.getString("libelle"));
                    utilisateur.setRole(role);
                }
            }
        }
    }

    private static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    private void validateUser(Utilisateur utilisateur, boolean requirePassword) {
        if (utilisateur.getEmail() == null || !utilisateur.getEmail().matches("(?i)^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new IllegalArgumentException("Une adresse email valide est obligatoire");
        }
        if (utilisateur.getNom() == null || utilisateur.getNom().isBlank()
                || utilisateur.getPrenom() == null || utilisateur.getPrenom().isBlank()) {
            throw new IllegalArgumentException("Le nom et le prénom sont obligatoires");
        }
        if (requirePassword && (utilisateur.getPasswordHash() == null || utilisateur.getPasswordHash().length() < 8)) {
            throw new IllegalArgumentException("Le mot de passe doit contenir au moins 8 caractères");
        }
    }
}
