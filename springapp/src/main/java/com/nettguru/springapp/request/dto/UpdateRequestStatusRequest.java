package com.nettguru.springapp.request.dto;

public class UpdateRequestStatusRequest {

    private String status;
    private String reviewNote;

    public UpdateRequestStatusRequest() {
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getReviewNote() {
        return reviewNote;
    }

    public void setReviewNote(String reviewNote) {
        this.reviewNote = reviewNote;
    }
}