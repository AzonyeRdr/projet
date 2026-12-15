package com.Am.demo.controller;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.Am.demo.model.OrdonnanceFille;
import com.Am.demo.model.PatientDTO;
import com.Am.demo.model.Utilisateur;
import com.Am.demo.service.medical.ConsultationService;
import com.Am.demo.service.patient.Patientservice;

import jakarta.servlet.http.HttpServletRequest;
import mg.nathafw.annotation.MyController;
import mg.nathafw.annotation.APIAnnotation;
import mg.nathafw.annotation.Param;
import mg.nathafw.annotation.URLAnnotation;
import mg.nathafw.database.DatabaseManager;
import mg.nathafw.mapping.HTTPMethod;
import mg.nathafw.util.ModelView;

@MyController
public class ConsultationController {
    private final ConsultationService service = new ConsultationService();
    private final Patientservice patientService = new Patientservice();

    @URLAnnotation(value = "/consultations/create", httpMethod = HTTPMethod.GET)
    public ModelView form(@Param("idPatient") int patientId, HttpServletRequest request, DatabaseManager dm)
            throws Exception {
        Utilisateur doctor = currentDoctor(request);
        if (doctor == null) return new ModelView("auth/login.jsp");
        return formView(dm, doctor, patientId);
    }

    @URLAnnotation(value = "/consultations/create", httpMethod = HTTPMethod.POST)
    public ModelView create(@Param("idPatient") int patientId,
            @Param("temperature") String temperature, @Param("bpm") int bpm,
            @Param("tension") String tension, @Param("idEtablissement") int establishmentId,
            @Param("nouvelEtablissement") String newEstablishment,
            HttpServletRequest request, DatabaseManager dm) throws Exception {
        Utilisateur doctor = currentDoctor(request);
        if (doctor == null) return new ModelView("auth/login.jsp");
        try {
            List<OrdonnanceFille> lines = prescriptionLines(request);
            BigDecimal temp = temperature == null || temperature.isBlank() ? null : new BigDecimal(temperature);
            service.create(dm, doctor.getId(), patientId, temp, bpm, tension, establishmentId,
                    newEstablishment, lines);
            return historyView(dm, patientId, false).add("message", "Consultation et ordonnance enregistrées.");
        } catch (IllegalArgumentException exception) {
            return formView(dm, doctor, patientId).add("error", exception.getMessage());
        }
    }

    /** Page publique ouverte par le QR code. */
    @URLAnnotation(value = "/patient/history", httpMethod = HTTPMethod.GET)
    public ModelView publicHistory(@Param("idPatient") String patientIdentifier, DatabaseManager dm) throws Exception {
        int patientId = patientService.resolvePatientId(dm, patientIdentifier);
        return historyView(dm, patientId, true);
    }

    @APIAnnotation(value = "/api/patient/history", httpMethod = HTTPMethod.GET)
    public Map<String, Object> patientHistoryApi(@Param("idPatient") String patientIdentifier, DatabaseManager dm)
            throws Exception {
        Map<String, Object> response = new LinkedHashMap<>();
        int patientId = patientService.resolvePatientId(dm, patientIdentifier);
        PatientDTO patient = patientService.getPatientDetail(dm, patientId);
        if (patient == null) {
            response.put("error", "Patient introuvable.");
            return response;
        }

        Map<String, Object> patientData = new LinkedHashMap<>();
        patientData.put("id", patient.getIdUtilisateur());
        patientData.put("nom", patient.getNom());
        patientData.put("prenom", patient.getPrenom());
        patientData.put("idVital", patient.getIdVital());
        response.put("patient", patientData);

        response.put("consultations", service.listConsultations(dm, patientId).stream().map(item -> {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("dateConsultation", item.getDateConsultation() == null ? null : item.getDateConsultation().toString());
            data.put("medecin", item.getMedecinNom());
            data.put("etablissement", item.getEtablissementNom());
            data.put("temperature", item.getTemperature());
            data.put("bpm", item.getBpm() == 0 ? null : item.getBpm());
            data.put("tension", item.getTension());
            return data;
        }).toList());

        response.put("ordonnances", service.listOrdonnances(dm, patientId).stream().map(order -> {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("id", order.getId());
            data.put("date", order.getDate() == null ? null : order.getDate().toString());
            data.put("lignes", order.getLignes().stream().map(line -> {
                Map<String, Object> lineData = new LinkedHashMap<>();
                lineData.put("medoc", line.getMedoc());
                lineData.put("posologie", line.getPosologie());
                return lineData;
            }).toList());
            return data;
        }).toList());
        return response;
    }

    private ModelView formView(DatabaseManager dm, Utilisateur doctor, int patientId) throws Exception {
        PatientDTO patient = patientService.getPatientDetail(dm, patientId);
        if (patient == null) return new ModelView("consultation/form.jsp").add("error", "Patient introuvable.");
        return new ModelView("consultation/form.jsp").add("utilisateur", doctor).add("patientDetail", patient)
                .add("etablissements", service.listEtablissements(dm));
    }

    private ModelView historyView(DatabaseManager dm, int patientId, boolean publicAccess) throws Exception {
        PatientDTO patient = patientService.getPatientDetail(dm, patientId);
        ModelView view = new ModelView("consultation/history.jsp").add("publicAccess", publicAccess);
        if (patient == null) return view.add("error", "Patient introuvable.");
        return view.add("patientDetail", patient)
                .add("consultations", service.listConsultations(dm, patientId))
                .add("ordonnances", service.listOrdonnances(dm, patientId));
    }

    private Utilisateur currentDoctor(HttpServletRequest request) {
        Object value = request.getSession(false) == null ? null : request.getSession(false).getAttribute("utilisateur");
        if (!(value instanceof Utilisateur user) || user.getRole() == null
                || !"medecin".equalsIgnoreCase(user.getRole().getLibelle())) return null;
        return user;
    }

    private void addLine(List<OrdonnanceFille> lines, String drug, String dosage) {
        if ((drug == null || drug.isBlank()) && (dosage == null || dosage.isBlank())) return;
        if (drug == null || drug.isBlank() || dosage == null || dosage.isBlank())
            throw new IllegalArgumentException("Chaque médicament doit avoir une posologie.");
        OrdonnanceFille line = new OrdonnanceFille(); line.setMedoc(drug); line.setPosologie(dosage); lines.add(line);
    }

    private List<OrdonnanceFille> prescriptionLines(HttpServletRequest request) {
        String[] drugs = request.getParameterValues("medoc");
        String[] dosages = request.getParameterValues("posologie");
        if (drugs == null && dosages == null) return new ArrayList<>();
        if (drugs == null || dosages == null || drugs.length != dosages.length)
            throw new IllegalArgumentException("Chaque médicament doit avoir une posologie.");

        List<OrdonnanceFille> lines = new ArrayList<>();
        for (int index = 0; index < drugs.length; index++) {
            addLine(lines, drugs[index], dosages[index]);
        }
        return lines;
    }
}
