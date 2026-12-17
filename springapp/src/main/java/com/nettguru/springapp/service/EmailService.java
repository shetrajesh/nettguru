
package com.nettguru.springapp.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String fromEmail;

    @Value("${app.frontend-url}")
    private String frontendUrl;

    public EmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    public void sendInvitationEmail(
            String recipientEmail,
            String recipientName,
            String invitationToken,
            String invitationType) {

        String invitationLink = frontendUrl
                + "/accept-invitation?token="
                + invitationToken;

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromEmail);
        message.setTo(recipientEmail);
        message.setSubject("You're invited to NettGuru");

        message.setText(
                "Hello " + recipientName + ",\n\n"
                + "You have been invited to join NettGuru as a "
                + invitationType + ".\n\n"
                + "To accept your invitation and complete registration, "
                + "open this link:\n"
                + invitationLink + "\n\n"
                + "This invitation expires in 72 hours.\n\n"
                + "If you weren't expecting this invitation, you can "
                + "ignore this email.\n\n"
                + "Regards,\n"
                + "NettGuru Team"
        );

        mailSender.send(message);
    }

    public void sendInvitationOtp(
            String recipientEmail,
            String recipientName,
            String otp) {

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromEmail);
        message.setTo(recipientEmail);
        message.setSubject("Your NettGuru registration verification code");

        message.setText(
                "Hello " + recipientName + ",\n\n"
                + "Your NettGuru registration verification code is: "
                + otp + "\n\n"
                + "This code is valid for 10 minutes and can only be used once.\n\n"
                + "If you did not request this code, you can ignore this email.\n\n"
                + "Regards,\n"
                + "NettGuru Team"
        );

        mailSender.send(message);
    }

    public void sendSecuritySettingsOtp(
            String recipientEmail,
            String recipientName,
            String otp,
            String action) {

        String actionText = "ENABLE".equalsIgnoreCase(action)
                ? "enable"
                : "disable";

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromEmail);
        message.setTo(recipientEmail);

        message.setSubject(
                "NettGuru - Security Settings Verification"
        );

        message.setText(
                "Hello " + recipientName + ",\n\n"
                + "We received a request to " + actionText
                + " second-step verification on your NettGuru account.\n\n"
                + "Your verification code is: " + otp + "\n\n"
                + "This code is valid for 10 minutes and can only be used once.\n\n"
                + "If you did not request this change, do not share this code "
                + "with anyone and contact the NettGuru team.\n\n"
                + "Regards,\n"
                + "NettGuru Team"
        );

        mailSender.send(message);
    }

    public void sendLoginOtp(
            String recipientEmail,
            String recipientName,
            String otp) {

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromEmail);
        message.setTo(recipientEmail);

        message.setSubject(
                "NettGuru - Login Verification Code"
        );

        message.setText(
                "Hello " + recipientName + ",\n\n"
                + "A login attempt was made on your NettGuru account.\n\n"
                + "Your login verification code is: " + otp + "\n\n"
                + "This code is valid for 10 minutes and can only be used once.\n\n"
                + "If you did not attempt to log in, do not share this code "
                + "with anyone. Please contact the NettGuru team if you "
                + "suspect unauthorized access.\n\n"
                + "Regards,\n"
                + "NettGuru Team"
        );

        mailSender.send(message);
    }

    public void sendPasswordResetOtp(
            String recipientEmail,
            String recipientName,
            String otp) {

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromEmail);
        message.setTo(recipientEmail);

        message.setSubject(
                "NettGuru - Password Reset Verification Code"
        );

        message.setText(
                "Hello " + recipientName + ",\n\n"
                + "We received a request to reset your NettGuru account password.\n\n"
                + "Your password reset verification code is: "
                + otp + "\n\n"
                + "This code is valid for 10 minutes and can only be used once.\n\n"
                + "If you did not request a password reset, please ignore "
                + "this email. Do not share this code with anyone.\n\n"
                + "Regards,\n"
                + "NettGuru Team"
        );

        mailSender.send(message);
    }

    public void sendReportReadyEmail(
            String recipientEmail,
            String recipientName,
            String reportName,
            String reportingMonth,
            Long reportId) {

        String reportLink = frontendUrl
                + "/client/reports/"
                + reportId;

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromEmail);
        message.setTo(recipientEmail);

        message.setSubject(
                "NettGuru - Your report is ready"
        );

        message.setText(
                "Hello " + recipientName + ",\n\n"
                + "Good news! Your report has been reviewed and approved.\n\n"
                + "Report: " + reportName + "\n"
                + "Reporting month: " + reportingMonth + "\n\n"
                + "You can now view and download your report from your "
                + "NettGuru Client Portal:\n"
                + reportLink + "\n\n"
                + "Please note that the report will be available for "
                + "30 days from its approval date.\n\n"
                + "Regards,\n"
                + "NettGuru Team"
        );

        mailSender.send(message);
    }

    // Notify client when an Associate creates a new document request
    public void sendDocumentRequestEmail(
            String recipientEmail,
            String recipientName,
            String requestTitle,
            String reportingMonth,
            String description,
            String dueDate) {

        String requestsLink = frontendUrl + "/client/requests";

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromEmail);
        message.setTo(recipientEmail);

        message.setSubject(
                "NettGuru - New document request"
        );

        message.setText(
                "Hello " + recipientName + ",\n\n"
                + "Your NettGuru team has requested documents or "
                + "information from you.\n\n"
                + "Request: " + requestTitle + "\n"
                + "Reporting month: " + reportingMonth + "\n"
                + "Description: "
                + (description == null || description.isBlank()
                        ? "Please review the request in your portal."
                        : description)
                + "\n"
                + "Due date: " + dueDate + "\n\n"
                + "Please open your Client Portal to review the request "
                + "and upload the required documents:\n"
                + requestsLink + "\n\n"
                + "Regards,\n"
                + "NettGuru Team"
        );

        mailSender.send(message);
    }

    // Notify client when an Associate requests corrections
    public void sendRequestCorrectionEmail(
            String recipientEmail,
            String recipientName,
            String requestTitle,
            String reportingMonth,
            String correctionNote,
            String dueDate) {

        String requestsLink = frontendUrl + "/client/requests";

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromEmail);
        message.setTo(recipientEmail);

        message.setSubject(
                "NettGuru - Additional information required"
        );

        message.setText(
                "Hello " + recipientName + ",\n\n"
                + "Your NettGuru team has reviewed your submission "
                + "and requires some corrections or additional information.\n\n"
                + "Request: " + requestTitle + "\n"
                + "Reporting month: " + reportingMonth + "\n"
                + "Correction details:\n"
                + correctionNote + "\n\n"
                + "Due date: " + dueDate + "\n\n"
                + "Please open your Client Portal to review the corrections "
                + "and submit the required documents:\n"
                + requestsLink + "\n\n"
                + "Regards,\n"
                + "NettGuru Team"
        );

        mailSender.send(message);
    }
}
