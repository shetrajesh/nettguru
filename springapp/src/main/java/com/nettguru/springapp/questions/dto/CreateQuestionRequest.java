
package com.nettguru.springapp.questions.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class CreateQuestionRequest {

    @NotNull(message = "Client ID is required.")
    private Long clientId;

    @NotBlank(message = "Transaction name is required.")
    @Size(max = 200, message = "Transaction name cannot exceed 200 characters.")
    private String transactionName;

    @NotNull(message = "Transaction date is required.")
    private LocalDate transactionDate;

    @NotNull(message = "Transaction amount is required.")
    @DecimalMin(value = "0.00", message = "Amount cannot be negative.")
    private BigDecimal amount;

    @Size(max = 150, message = "Account name cannot exceed 150 characters.")
    private String accountName;

    @NotBlank(message = "Question text is required.")
    @Size(max = 1000, message = "Question cannot exceed 1000 characters.")
    private String questionText;

    public Long getClientId() {
        return clientId;
    }

    public void setClientId(Long clientId) {
        this.clientId = clientId;
    }

    public String getTransactionName() {
        return transactionName;
    }

    public void setTransactionName(String transactionName) {
        this.transactionName = transactionName;
    }

    public LocalDate getTransactionDate() {
        return transactionDate;
    }

    public void setTransactionDate(LocalDate transactionDate) {
        this.transactionDate = transactionDate;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public String getAccountName() {
        return accountName;
    }

    public void setAccountName(String accountName) {
        this.accountName = accountName;
    }

    public String getQuestionText() {
        return questionText;
    }

    public void setQuestionText(String questionText) {
        this.questionText = questionText;
    }
}
