
package com.nettguru.springapp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class ClientAccountUpdateRequest {

    @NotBlank(message = "First name is required.")
    @Size(max = 100, message = "First name cannot exceed 100 characters.")
    private String firstName;

    @NotBlank(message = "Last name is required.")
    @Size(max = 100, message = "Last name cannot exceed 100 characters.")
    private String lastName;

    @Pattern(
            regexp = "^[0-9+()\\-\\s]{7,20}$",
            message = "Please enter a valid phone number."
    )
    private String mobileNumber;

    private Boolean reportReadyNotification;

    private Boolean documentRequestNotification;

    public ClientAccountUpdateRequest() {
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getMobileNumber() {
        return mobileNumber;
    }

    public void setMobileNumber(String mobileNumber) {
        this.mobileNumber = mobileNumber;
    }

    public Boolean getReportReadyNotification() {
        return reportReadyNotification;
    }

    public void setReportReadyNotification(Boolean reportReadyNotification) {
        this.reportReadyNotification = reportReadyNotification;
    }

    public Boolean getDocumentRequestNotification() {
        return documentRequestNotification;
    }

    public void setDocumentRequestNotification(Boolean documentRequestNotification) {
        this.documentRequestNotification = documentRequestNotification;
    }
}
