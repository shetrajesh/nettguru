
package com.nettguru.springapp.dto;

public class ClientAccountResponse {

    private String firstName;
    private String lastName;
    private String email;
    private String mobileNumber;
    private boolean secondStepEnabled;
    private boolean reportReadyNotification;
    private boolean documentRequestNotification;

    public ClientAccountResponse() {
    }

    public ClientAccountResponse(
            String firstName,
            String lastName,
            String email,
            String mobileNumber) {

        this(firstName, lastName, email, mobileNumber, false, true, true);
    }

    public ClientAccountResponse(
            String firstName,
            String lastName,
            String email,
            String mobileNumber,
            boolean secondStepEnabled) {

        this(firstName, lastName, email, mobileNumber,
                secondStepEnabled, true, true);
    }

    public ClientAccountResponse(
            String firstName,
            String lastName,
            String email,
            String mobileNumber,
            boolean secondStepEnabled,
            boolean reportReadyNotification,
            boolean documentRequestNotification) {

        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.mobileNumber = mobileNumber;
        this.secondStepEnabled = secondStepEnabled;
        this.reportReadyNotification = reportReadyNotification;
        this.documentRequestNotification = documentRequestNotification;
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

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getMobileNumber() {
        return mobileNumber;
    }

    public void setMobileNumber(String mobileNumber) {
        this.mobileNumber = mobileNumber;
    }

    public boolean isSecondStepEnabled() {
        return secondStepEnabled;
    }

    public void setSecondStepEnabled(boolean secondStepEnabled) {
        this.secondStepEnabled = secondStepEnabled;
    }

    public boolean isReportReadyNotification() {
        return reportReadyNotification;
    }

    public void setReportReadyNotification(boolean reportReadyNotification) {
        this.reportReadyNotification = reportReadyNotification;
    }

    public boolean isDocumentRequestNotification() {
        return documentRequestNotification;
    }

    public void setDocumentRequestNotification(boolean documentRequestNotification) {
        this.documentRequestNotification = documentRequestNotification;
    }
}
