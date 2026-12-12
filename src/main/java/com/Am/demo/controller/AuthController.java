package com.Am.demo.controller;

import com.Am.demo.model.Utilisateur;
import com.Am.demo.service.MessageBroker;
import com.Am.demo.service.auth.Authservice;
import com.Am.demo.service.patient.Patientservice;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import mg.nathafw.annotation.MyController;
import mg.nathafw.annotation.Param;
import mg.nathafw.annotation.URLAnnotation;
import mg.nathafw.database.DatabaseManager;
import mg.nathafw.mapping.HTTPMethod;
import mg.nathafw.util.ModelView;

@MyController
public class AuthController {
    private final Authservice authservice = new Authservice();
    private final Patientservice patientservice = new Patientservice();

    @URLAnnotation(value = "/", httpMethod = HTTPMethod.GET)
    public ModelView home() {
        MessageBroker broker = MessageBroker.getInstance();
        return new ModelView("home.jsp")
                .add("brokerMessages", broker.getRecentMessages())
                .add("brokerStatus", "Actif");
    }

    @URLAnnotation(value = "/auth/login", httpMethod = HTTPMethod.GET)
    public ModelView loginForm(DatabaseManager dm, HttpServletRequest request) throws Exception {
        ModelView view = new ModelView("auth/login.jsp");
        HttpSession session = request.getSession(false);
        if (session != null) {
            Object registrationMessage = session.getAttribute("registrationMessage");
            if (registrationMessage != null) {
                view.add("message", registrationMessage);
                session.removeAttribute("registrationMessage");
            }
        }
        return view;
    }

    @URLAnnotation(value = "/auth/login", httpMethod = HTTPMethod.POST)
    public ModelView login(@Param("email") String email, @Param("password") String password,
            DatabaseManager dm, HttpServletRequest request) throws Exception {
        Utilisateur utilisateur = authservice.authenticate(dm, email, password);
        if (utilisateur == null) {
            return loginForm(dm, request).add("error", "Email ou mot de passe incorrect.").add("email", email);
        }
        HttpSession session = request.getSession(true);
        session.setAttribute("utilisateur", utilisateur);
        session.setAttribute("email", utilisateur.getEmail());
        session.setAttribute("role", utilisateur.getRole().getLibelle());
        return profileView(dm, utilisateur);
    }

    @URLAnnotation(value = "/auth/register", httpMethod = HTTPMethod.GET)
    public ModelView registerForm(DatabaseManager dm) throws Exception {
        return new ModelView("auth/register.jsp");
    }

    @URLAnnotation(value = "/auth/register", httpMethod = HTTPMethod.POST)
    public ModelView register(@Param("utilisateur") Utilisateur utilisateur,
            @Param("email") String email, @Param("password") String password,
            DatabaseManager dm, HttpServletRequest request) throws Exception {
        String nom = utilisateur == null ? null : utilisateur.getNom();
        String prenom = utilisateur == null ? null : utilisateur.getPrenom();
        if (nom == null || nom.isBlank() || prenom == null || prenom.isBlank()
                || email == null || !email.matches("(?i)^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
                || password == null || password.length() < 8) {
            ModelView view = registerForm(dm);
            return view
                    .add("error",
                            "Saisissez un nom, un prénom, un email valide et un mot de passe d'au moins 8 caractères.")
                    .add("nom", nom).add("prenom", prenom).add("email", email);
        }
        utilisateur.setEmail(email);
        var role = authservice.listRoles(dm).stream()
                .filter(candidate -> "patient".equalsIgnoreCase(candidate.getLibelle()))
                .findFirst().orElseThrow(() -> new IllegalStateException("Le rôle patient est introuvable."));
        utilisateur.setRole(role);
        if (authservice.emailExists(dm, email)) {
            return registerForm(dm).add("error", "Cette adresse email est déjà utilisée.")
                    .add("nom", nom).add("prenom", prenom).add("email", email);
        }
        utilisateur.setNom(nom.trim());
        utilisateur.setPrenom(prenom.trim());
        utilisateur.setRole(role);
        authservice.register(dm, utilisateur, password);
        request.getSession(true).setAttribute("registrationMessage",
                "Compte créé. Vous pouvez vous connecter avec votre adresse email.");
        MessageBroker broker = MessageBroker.getInstance();
        broker.publish("system", "Nouvel utilisateur enregistré : " + utilisateur.getEmail());
        
        return loginForm(dm, request);
    }

    @URLAnnotation(value = "/auth/profile", httpMethod = HTTPMethod.GET)
    public ModelView profile(HttpServletRequest request, DatabaseManager dm) throws Exception {
        Utilisateur utilisateur = currentUser(request);
        if (utilisateur == null)
            return loginForm(dm, request);

        return profileView(dm, utilisateur);
    }

    @URLAnnotation(value = "/auth/profile/edit", httpMethod = HTTPMethod.GET)
    public ModelView editForm(HttpServletRequest request, DatabaseManager dm) throws Exception {
        Utilisateur utilisateur = currentUser(request);
        return utilisateur == null ? loginForm(dm, request)
                : new ModelView("auth/edit-profile.jsp").add("utilisateur", utilisateur);
    }

    @URLAnnotation(value = "/auth/profile/edit", httpMethod = HTTPMethod.POST)
    public ModelView updateProfile(@Param("nom") String nom, @Param("prenom") String prenom,
            @Param("email") String email, @Param("password") String password,
            HttpServletRequest request, DatabaseManager dm) throws Exception {
        Utilisateur utilisateur = currentUser(request);
        if (utilisateur == null)
            return loginForm(dm, request);
        if (nom == null || nom.isBlank() || prenom == null || prenom.isBlank()
                || email == null || !email.matches("(?i)^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            return new ModelView("auth/edit-profile.jsp").add("utilisateur", utilisateur)
                    .add("error", "Le nom, le prénom et un email valide sont obligatoires.")
                    .add("nom", nom).add("prenom", prenom).add("email", email);
        }
        if (password != null && !password.isBlank() && password.length() < 8) {
            return new ModelView("auth/edit-profile.jsp").add("utilisateur", utilisateur)
                    .add("error", "Le nouveau mot de passe doit contenir au moins 8 caractères.")
                    .add("nom", nom).add("prenom", prenom).add("email", email);
        }
        if (!email.equalsIgnoreCase(utilisateur.getEmail()) && authservice.emailExists(dm, email)) {
            return new ModelView("auth/edit-profile.jsp").add("utilisateur", utilisateur)
                    .add("error", "Cette adresse email est déjà utilisée.")
                    .add("nom", nom).add("prenom", prenom).add("email", email);
        }
        utilisateur.setNom(nom.trim());
        utilisateur.setPrenom(prenom.trim());
        utilisateur.setEmail(email.trim());
        authservice.updateAccount(dm, utilisateur, password);
        request.getSession(true).setAttribute("email", utilisateur.getEmail());
        request.getSession(true).setAttribute("utilisateur", utilisateur);
        return profileView(dm, utilisateur);
    }

    @URLAnnotation(value = "/auth/logout", httpMethod = HTTPMethod.GET)
    public ModelView logout(HttpServletRequest request, DatabaseManager dm) throws Exception {
        HttpSession session = request.getSession(false);
        if (session != null)
            session.invalidate();
        return loginForm(dm, request);
    }

    private Utilisateur currentUser(HttpServletRequest request) {
        Object value = request.getSession(false) == null ? null : request.getSession(false).getAttribute("utilisateur");
        return value instanceof Utilisateur utilisateur ? utilisateur : null;
    }

    private ModelView profileView(DatabaseManager dm, Utilisateur utilisateur) throws Exception {
        boolean isPatient = utilisateur.getRole() != null
                && "patient".equalsIgnoreCase(utilisateur.getRole().getLibelle());
        ModelView view = new ModelView("auth/profile.jsp")
                .add("utilisateur", utilisateur)
                .add("isPatient", isPatient)
                .add("isStaff", !isPatient);

        if (isPatient) {
            view.add("patient", authservice.getPatient(dm, utilisateur.getId()))
                    .add("patientQrUrl",
                            com.Am.demo.util.PatientQrUrl.build(
                                    qrCdnBaseUrl(), utilisateur.getId()));
        } else {
            view.add("patients", patientservice.listPatients(dm));
        }
        return view;
    }

    private String qrCdnBaseUrl() {
        String value = System.getProperty("patient.qr.cdnBaseUrl");
        if (value == null || value.isBlank())
            value = System.getenv("PATIENT_QR_CDN_BASE_URL");
        return value == null || value.isBlank() ? "http://localhost:8081" : value;
    }
}
