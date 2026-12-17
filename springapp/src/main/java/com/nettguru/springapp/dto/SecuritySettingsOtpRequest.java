
package com.nettguru.springapp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public class SecuritySettingsOtpRequest {

    @NotBlank(message = "Action is required.")
    @Pattern(
            regexp = "(?i)ENABLE|DISABLE",
            message = "Action must be ENABLE or DISABLE."
    )
    private String action;

    public SecuritySettingsOtpRequest() {
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }
}
