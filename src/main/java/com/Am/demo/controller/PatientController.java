package com.Am.demo.controller;

import java.sql.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.Am.demo.model.Patient;
import com.Am.demo.model.PatientDTO;
import com.Am.demo.model.Utilisateur;
import com.Am.demo.service.auth.Authservice;
import com.Am.demo.service.patient.Patientservice;
import com.Am.demo.service.MessageBroker;

import jakarta.servlet.http.HttpServletRequest;
import mg.nathafw.annotation.APIAnnotation;
import mg.nathafw.annotation.MyController;
import mg.nathafw.annotation.Param;
import mg.nathafw.annotation.URLAnnotation;
import mg.nathafw.database.DatabaseManager;
import mg.nathafw.mapping.HTTPMethod;
import mg.nathafw.util.ModelView;

@MyController
public class PatientController {
    private final Patientservice patientservice = new Patientservice();
    private final Authservice authservice = new Authservice();

    /** API consommée par le générateur autonome de QR codes. */
    @APIAnnotation(value = "/api/patients", httpMethod = HTTPMethod.GET)
    public List<Map<String, Object>> getAllPatientsApi(DatabaseManager dm) throws Exception {
        return patientservice.listPatients(dm).stream()
                .map(patient -> Map.<String, Object>of("idUtilisateur", patient.getIdUtilisateur()))
                .toList();
    }

    /** API de consultation des informations patient visée par le QR code. */
    @APIAnnotation(value = "/api/patient", httpMethod = HTTPMethod.GET)
    public Map<String, Object> findPatientByIdApi(@Param("idUtilisateur") String patientIdentifier,
            DatabaseManager dm) throws Exception {
        int idUtilisateur = patientservice.resolvePatientId(dm, patientIdentifier);
        PatientDTO patient = patientservice.getPatientDetail(dm, idUtilisateur);
        if (patient == null) {
            return Map.of("error", "Patient introuvable");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("idUtilisateur", patient.getIdUtilisateur());
        result.put("nom", patient.getNom());
        result.put("prenom", patient.getPrenom());
        result.put("role", patient.getRole());
        result.put("idVital", patient.getIdVital());
        result.put("dateNaissance", patient.getDateNaissance() == null ? null : patient.getDateNaissance().toString());
        result.put("lieuNaissance", patient.getLieuNaissance());
        result.put("genre", patient.getGenre());
        result.put("marie", patient.getMarie());
        return result;
    }

    /** Ajoute au profil la liste des dossiers destinés aux rôles de gestion. */
    @URLAnnotation(value = "/patients", httpMethod = HTTPMethod.GET)
    public ModelView listPatients(@Param("nom") String nom, @Param("idVital") String idVital,
            HttpServletRequest request, DatabaseManager dm) throws Exception {
        Object value = request.getSession(false) == null ? null : request.getSession(false).getAttribute("utilisateur");
        if (!(value instanceof Utilisateur utilisateur)) {
            return new ModelView("auth/login.jsp");
        }
        if (utilisateur.getRole() == null || "patient".equalsIgnoreCase(utilisateur.getRole().getLibelle())) {
            return new ModelView("auth/profile.jsp").add("utilisateur", utilisateur)
                    .add("isPatient", true).add("isStaff", false)
                    .add("patient", authservice.getPatient(dm, utilisateur.getId()));
        }

        return patientsView(dm, utilisateur, nom, idVital);
    }

    @URLAnnotation(value = "/patients/create", httpMethod = HTTPMethod.GET)
    public ModelView createPatientAccountForm(HttpServletRequest request) {
        Utilisateur utilisateur = currentUser(request);
        if (!isDoctor(utilisateur)) {
            return new ModelView("auth/login.jsp");
        }
        return new ModelView("patient/user-form.jsp")
                .add("utilisateur", utilisateur)
                .add("patientUser", new Utilisateur())
                .add("formAction", request.getContextPath() + "/patients/create");
    }

    @URLAnnotation(value = "/patients/create", httpMethod = HTTPMethod.POST)
    public ModelView createPatientAccount(@Param("nom") String nom, @Param("prenom") String prenom,
            @Param("email") String email, @Param("password") String password,
            HttpServletRequest request, DatabaseManager dm) throws Exception {
        Utilisateur connectedUser = currentUser(request);
        if (!isDoctor(connectedUser)) {
            return new ModelView("auth/login.jsp");
        }
        if (isBlank(nom) || isBlank(prenom) || !validEmail(email) || isBlank(password) || password.length() < 8) {
            return new ModelView("patient/user-form.jsp")
                    .add("utilisateur", connectedUser)
                    .add("patientUser", accountDraft(nom, prenom, email))
                    .add("formAction", request.getContextPath() + "/patients/create")
                    .add("email", email)
                    .add("error", "Nom, prénom, email valide et mot de passe d'au moins 8 caractères requis.");
        }
        if (authservice.emailExists(dm, email)) {
            return new ModelView("patient/user-form.jsp").add("utilisateur", connectedUser)
                    .add("patientUser", accountDraft(nom, prenom, email))
                    .add("email", email).add("formAction", request.getContextPath() + "/patients/create")
                    .add("error", "Cette adresse email est déjà utilisée.");
        }

        var roles = authservice.listRoles(dm);
        var patientRole = roles.stream()
                .filter(role -> "patient".equalsIgnoreCase(role.getLibelle()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Le rôle patient est introuvable."));
        Utilisateur patient = new Utilisateur(nom.trim(), prenom.trim());
        patient.setEmail(email);
        patient.setRole(patientRole);
        authservice.register(dm, patient, password);
        MessageBroker.getInstance().requestPatientQr(patient.getId());
        return patientsView(dm, connectedUser, null, null)
                .add("message", "Le compte patient a été créé.");
    }

    @URLAnnotation(value = "/patients/edit", httpMethod = HTTPMethod.GET)
    public ModelView editPatientAccountForm(@Param("idUtilisateur") int idUtilisateur,
            HttpServletRequest request, DatabaseManager dm) throws Exception {
        Utilisateur connectedUser = currentUser(request);
        if (!isDoctor(connectedUser)) {
            return new ModelView("auth/login.jsp");
        }

        Utilisateur patient = authservice.login(dm, idUtilisateur);
        if (!isPatient(patient)) {
            return patientsView(dm, connectedUser, null, null)
                    .add("error", "Patient introuvable.");
        }
        return new ModelView("patient/user-form.jsp")
                .add("utilisateur", connectedUser)
                .add("patientUser", patient)
                .add("formAction", request.getContextPath() + "/patients/edit");
    }

    @URLAnnotation(value = "/patients/edit", httpMethod = HTTPMethod.POST)
    public ModelView editPatientAccount(@Param("idUtilisateur") int idUtilisateur,
            @Param("nom") String nom, @Param("prenom") String prenom,
            @Param("email") String email, @Param("password") String password,
            HttpServletRequest request, DatabaseManager dm) throws Exception {
        Utilisateur connectedUser = currentUser(request);
        if (!isDoctor(connectedUser)) {
            return new ModelView("auth/login.jsp");
        }

        Utilisateur patient = authservice.login(dm, idUtilisateur);
        if (!isPatient(patient)) {
            return patientsView(dm, connectedUser, null, null)
                    .add("error", "Patient introuvable.");
        }
        if (isBlank(nom) || isBlank(prenom) || !validEmail(email)
                || (!isBlank(password) && password.length() < 8)) {
            return new ModelView("patient/user-form.jsp")
                    .add("utilisateur", connectedUser)
                    .add("patientUser", patient)
                    .add("formAction", request.getContextPath() + "/patients/edit")
                    .add("error", "Nom, prénom et email valide requis; un nouveau mot de passe doit contenir 8 caractères.")
                    .add("nom", nom)
                    .add("prenom", prenom).add("email", email);
        }
        if (!email.equalsIgnoreCase(patient.getEmail()) && authservice.emailExists(dm, email)) {
            return new ModelView("patient/user-form.jsp").add("utilisateur", connectedUser)
                    .add("patientUser", patient).add("email", email)
                    .add("formAction", request.getContextPath() + "/patients/edit")
                    .add("error", "Cette adresse email est déjà utilisée.");
        }

        patient.setNom(nom.trim());
        patient.setPrenom(prenom.trim());
        patient.setEmail(email.trim());
        authservice.updateAccount(dm, patient, password);
        return patientsView(dm, connectedUser, null, null)
                .add("message", "Le compte patient a été mis à jour.");
    }

    @URLAnnotation(value = "/patients/delete", httpMethod = HTTPMethod.POST)
    public ModelView deletePatientAccount(@Param("idUtilisateur") int idUtilisateur,
            HttpServletRequest request, DatabaseManager dm) throws Exception {
        Utilisateur connectedUser = currentUser(request);
        if (!isDoctor(connectedUser)) {
            return new ModelView("auth/login.jsp");
        }

        boolean deleted = authservice.deleteAccount(dm, idUtilisateur);
        return patientsView(dm, connectedUser, null, null)
                .add(deleted ? "message" : "error",
                        deleted ? "Le compte patient a été supprimé." : "Patient introuvable.");
    }

    @URLAnnotation(value = "/patient/detail", httpMethod = HTTPMethod.GET)
    public ModelView patientDetail(@Param("idUtilisateur") int idUtilisateur,
            HttpServletRequest request, DatabaseManager dm) throws Exception {
        Object value = request.getSession(false) == null ? null : request.getSession(false).getAttribute("utilisateur");
        if (!(value instanceof Utilisateur connectedUser) || connectedUser.getRole() == null
                || "patient".equalsIgnoreCase(connectedUser.getRole().getLibelle())) {
            return new ModelView("auth/login.jsp");
        }

        PatientDTO detail = patientservice.getPatientDetail(dm, idUtilisateur);
        if (detail == null) {
            return new ModelView("patient/detail.jsp")
                    .add("utilisateur", connectedUser)
                    .add("patientDetail", null)
                    .add("error", "Patient introuvable.");
        }
        return new ModelView("patient/detail.jsp")
                .add("utilisateur", connectedUser)
                .add("patientDetail", detail)
                .add("patientQrUrl", com.Am.demo.util.PatientQrUrl.build(
                        qrCdnBaseUrl(), idUtilisateur));
    }

    @URLAnnotation(value = "/patient/profile/edit", httpMethod = HTTPMethod.GET)
    public ModelView editPatientProfile(HttpServletRequest request, DatabaseManager dm) throws Exception {
        Object value = request.getSession(false) == null ? null : request.getSession(false).getAttribute("utilisateur");
        if (!(value instanceof Utilisateur utilisateur) || utilisateur.getRole() == null
                || !"patient".equalsIgnoreCase(utilisateur.getRole().getLibelle())) {
            return new ModelView("auth/login.jsp");
        }
        Patient patient = authservice.getPatient(dm, utilisateur.getId());
        if (patient == null) {
            patient = new Patient();
            patient.setIdUtilisateur(utilisateur.getId());
        }
        return new ModelView("patient/edit.jsp").add("utilisateur", utilisateur).add("patient", patient)
                .add("formAction", request.getContextPath() + (patient.getIdVital() == null
                        ? "/patient/create" : "/patient/profile/edit"));
    }

    @URLAnnotation(value = "/patient/profile/edit", httpMethod = HTTPMethod.POST)
    public ModelView updatePatientProfile(@Param("idVital") String idVital,
            @Param("dateNaissance") String dateNaissance, @Param("lieuNaissance") String lieuNaissance,
            @Param("genre") String genre, @Param("marie") boolean marie,
            HttpServletRequest request, DatabaseManager dm) throws Exception {
        Object value = request.getSession(false) == null ? null : request.getSession(false).getAttribute("utilisateur");
        if (!(value instanceof Utilisateur utilisateur) || utilisateur.getRole() == null
                || !"patient".equalsIgnoreCase(utilisateur.getRole().getLibelle())) {
            return new ModelView("auth/login.jsp");
        }
        Patient patient = new Patient();
        patient.setIdVital(idVital);
        patient.setIdUtilisateur(utilisateur.getId());
        patient.setDateNaissance(Date.valueOf(dateNaissance));
        patient.setLieuNaissance(lieuNaissance);
        patient.setGenre(genre);
        patient.setMarie(marie);
        patientservice.updateData(dm, patient);
        request.getSession(true).setAttribute("patientMessage", "Votre dossier a été mis à jour.");
        return new ModelView("auth/profile.jsp").add("utilisateur", utilisateur)
                .add("isPatient", true).add("isStaff", false)
                .add("patient", authservice.getPatient(dm, utilisateur.getId()));
    }

    @URLAnnotation(value = "/patient/create", httpMethod = HTTPMethod.GET)
    public ModelView createPatientForm(HttpServletRequest request) {
        Object value = request.getSession(false) == null ? null : request.getSession(false).getAttribute("utilisateur");
        if (!(value instanceof Utilisateur utilisateur)) {
            return new ModelView("auth/login.jsp");
        }
        Patient patient = new Patient();
        patient.setIdUtilisateur(utilisateur.getId());
        return new ModelView("patient/edit.jsp").add("utilisateur", utilisateur).add("patient", patient)
                .add("formAction", request.getContextPath() + "/patient/create");
    }

    @URLAnnotation(value = "/patient/create", httpMethod = HTTPMethod.POST)
    public ModelView createPatient(@Param("dateNaissance") String dateNaissance,
            @Param("lieuNaissance") String lieuNaissance, @Param("genre") String genre,
            @Param("marie") boolean marie,
            HttpServletRequest request, DatabaseManager dm) throws Exception {
        Object value = request.getSession(false) == null ? null : request.getSession(false).getAttribute("utilisateur");
        if (!(value instanceof Utilisateur utilisateur)) {
            return new ModelView("auth/login.jsp");
        }
        Patient patient = new Patient();
        patient.setIdUtilisateur(utilisateur.getId());
        patient.setDateNaissance(Date.valueOf(dateNaissance));
        patient.setLieuNaissance(lieuNaissance);
        patient.setGenre(genre);
        patient.setMarie(marie);
        patientservice.saveData(dm, patient);
        request.getSession(true).setAttribute("patientMessage", "Votre dossier a été créé.");
        return new ModelView("auth/profile.jsp").add("utilisateur", utilisateur)
                .add("isPatient", true).add("isStaff", false)
                .add("patient", patient);
    }

    private ModelView patientsView(DatabaseManager dm, Utilisateur utilisateur, String nom, String idVital)
            throws Exception {
        return new ModelView("auth/profile.jsp").add("utilisateur", utilisateur)
                .add("isPatient", false).add("isStaff", true)
                .add("patients", patientservice.searchPatients(dm, nom, idVital))
                .add("searchNom", nom == null ? "" : nom)
                .add("searchIdVital", idVital == null ? "" : idVital);
    }

    private Utilisateur currentUser(HttpServletRequest request) {
        Object value = request.getSession(false) == null ? null : request.getSession(false).getAttribute("utilisateur");
        return value instanceof Utilisateur utilisateur ? utilisateur : null;
    }

    private boolean isDoctor(Utilisateur utilisateur) {
        return utilisateur != null && utilisateur.getRole() != null
                && "medecin".equalsIgnoreCase(utilisateur.getRole().getLibelle());
    }

    private boolean isPatient(Utilisateur utilisateur) {
        return utilisateur != null && utilisateur.getRole() != null
                && "patient".equalsIgnoreCase(utilisateur.getRole().getLibelle());
    }

    private boolean validEmail(String email) {
        return email != null && email.matches("(?i)^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    }

    private Utilisateur accountDraft(String nom, String prenom, String email) {
        Utilisateur draft = new Utilisateur(isBlank(nom) ? "" : nom.trim(), isBlank(prenom) ? "" : prenom.trim());
        draft.setEmail(email);
        return draft;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private String qrCdnBaseUrl() {
        String value = System.getProperty("patient.qr.cdnBaseUrl");
        if (value == null || value.isBlank()) value = System.getenv("PATIENT_QR_CDN_BASE_URL");
        return value == null || value.isBlank() ? "http://localhost:8081" : value;
    }
}
