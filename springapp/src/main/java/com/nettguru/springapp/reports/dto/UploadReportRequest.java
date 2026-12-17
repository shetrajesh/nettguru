
package com.nettguru.springapp.reports.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class UploadReportRequest {

    @NotNull(message = "Client ID is required.")
    private Long clientId;

    @NotBlank(message = "Report name is required.")
    @Size(max = 200, message = "Report name cannot exceed 200 characters.")
    private String reportName;

    @NotBlank(message = "Reporting month is required.")
    @Pattern(
        regexp = "^\\d{4}-(0[1-9]|1[0-2])$",
        message = "Reporting month must use YYYY-MM format."
    )
    private String reportingMonth;

    @Size(max = 1000, message = "Description cannot exceed 1000 characters.")
    private String description;

    public UploadReportRequest() {
    }

    public Long getClientId() {
        return clientId;
    }

    public void setClientId(Long clientId) {
        this.clientId = clientId;
    }

    public String getReportName() {
        return reportName;
    }

    public void setReportName(String reportName) {
        this.reportName = reportName;
    }

    public String getReportingMonth() {
        return reportingMonth;
    }

    public void setReportingMonth(String reportingMonth) {
        this.reportingMonth = reportingMonth;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
