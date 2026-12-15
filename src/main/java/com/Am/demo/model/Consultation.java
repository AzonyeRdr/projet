package com.Am.demo.model;

import java.math.BigDecimal;
import java.sql.Timestamp;

public class Consultation {
    private int id, idMedecin, idPatient, bpm, idEtablissement, idOrdonnance;
    private BigDecimal temperature;
    private String tension, medecinNom, etablissementNom, patientNom;
    private Timestamp dateConsultation;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getIdMedecin() { return idMedecin; }
    public void setIdMedecin(int idMedecin) { this.idMedecin = idMedecin; }
    public int getIdPatient() { return idPatient; }
    public void setIdPatient(int idPatient) { this.idPatient = idPatient; }
    public int getBpm() { return bpm; }
    public void setBpm(int bpm) { this.bpm = bpm; }
    public int getIdEtablissement() { return idEtablissement; }
    public void setIdEtablissement(int value) { this.idEtablissement = value; }
    public int getIdOrdonnance() { return idOrdonnance; }
    public void setIdOrdonnance(int value) { this.idOrdonnance = value; }
    public BigDecimal getTemperature() { return temperature; }
    public void setTemperature(BigDecimal value) { this.temperature = value; }
    public String getTension() { return tension; }
    public void setTension(String value) { this.tension = value; }
    public Timestamp getDateConsultation() { return dateConsultation; }
    public void setDateConsultation(Timestamp value) { this.dateConsultation = value; }
    public String getMedecinNom() { return medecinNom; }
    public void setMedecinNom(String value) { this.medecinNom = value; }
    public String getEtablissementNom() { return etablissementNom; }
    public void setEtablissementNom(String value) { this.etablissementNom = value; }
    public String getPatientNom() { return patientNom; }
    public void setPatientNom(String value) { this.patientNom = value; }
}
