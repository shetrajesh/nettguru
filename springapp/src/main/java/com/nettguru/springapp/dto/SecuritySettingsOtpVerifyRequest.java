
package com.nettguru.springapp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public class SecuritySettingsOtpVerifyRequest {

    @NotBlank(message = "Action is required.")
    @Pattern(
            regexp = "(?i)ENABLE|DISABLE",
            message = "Action must be ENABLE or DISABLE."
    )
    private String action;

    @NotBlank(message = "Verification code is required.")
    @Pattern(
            regexp = "\\d{6}",
            message = "Verification code must contain exactly six digits."
    )
    private String otp;

    public SecuritySettingsOtpVerifyRequest() {
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public String getOtp() {
        return otp;
    }

    public void setOtp(String otp) {
        this.otp = otp;
    }
}
