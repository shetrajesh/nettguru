
package com.nettguru.springapp.dto;

public class SecondStepVerificationRequest {

    private boolean enabled;

    public SecondStepVerificationRequest() {
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }
}
