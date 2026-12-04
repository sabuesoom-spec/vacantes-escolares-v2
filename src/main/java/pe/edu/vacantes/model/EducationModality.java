package pe.edu.vacantes.model;

public enum EducationModality {
    REGULAR("Educación Básica Regular (EBR)"),
    CEBA("CEBA / Adultos");

    private final String label;

    EducationModality(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}