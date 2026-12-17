
package com.nettguru.springapp.document.dto;

public class DocumentUploadRequest {

    private String reportingMonth;
    private String noteForTeam;

    public DocumentUploadRequest() {
    }

    public DocumentUploadRequest(String reportingMonth, String noteForTeam) {
        this.reportingMonth = reportingMonth;
        this.noteForTeam = noteForTeam;
    }

    public String getReportingMonth() {
        return reportingMonth;
    }

    public void setReportingMonth(String reportingMonth) {
        this.reportingMonth = reportingMonth;
    }

    public String getNoteForTeam() {
        return noteForTeam;
    }

    public void setNoteForTeam(String noteForTeam) {
        this.noteForTeam = noteForTeam;
    }
}
