
package com.nettguru.springapp.questions.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class SubmitQuestionAnswerRequest {

    @NotBlank(message = "Please select an answer.")
    private String selectedAnswer;

    @Size(max = 1000, message = "Additional details cannot exceed 1000 characters.")
    private String additionalDetails;

    public String getSelectedAnswer() {
        return selectedAnswer;
    }

    public void setSelectedAnswer(String selectedAnswer) {
        this.selectedAnswer = selectedAnswer;
    }

    public String getAdditionalDetails() {
        return additionalDetails;
    }

    public void setAdditionalDetails(String additionalDetails) {
        this.additionalDetails = additionalDetails;
    }
}
