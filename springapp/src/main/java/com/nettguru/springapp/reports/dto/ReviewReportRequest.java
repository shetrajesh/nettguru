
package com.nettguru.springapp.reports.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class ReviewReportRequest {

    @NotBlank(message = "Review decision is required.")
    private String decision;

    @Size(max = 1000, message = "Review note cannot exceed 1000 characters.")
    private String reviewNote;

    public ReviewReportRequest() {
    }

    public String getDecision() {
        return decision;
    }

    public void setDecision(String decision) {
        this.decision = decision;
    }

    public String getReviewNote() {
        return reviewNote;
    }

    public void setReviewNote(String reviewNote) {
        this.reviewNote = reviewNote;
    }
}
