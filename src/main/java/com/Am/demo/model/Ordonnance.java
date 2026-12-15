package com.Am.demo.model;

import java.sql.Date;
import java.util.ArrayList;
import java.util.List;

public class Ordonnance {
    private int id;
    private Date date;
    private int idPatient;
    private List<OrdonnanceFille> lignes = new ArrayList<>();

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public Date getDate() { return date; }
    public void setDate(Date date) { this.date = date; }
    public int getIdPatient() { return idPatient; }
    public void setIdPatient(int idPatient) { this.idPatient = idPatient; }
    public List<OrdonnanceFille> getLignes() { return lignes; }
    public void setLignes(List<OrdonnanceFille> lignes) { this.lignes = lignes; }
}
