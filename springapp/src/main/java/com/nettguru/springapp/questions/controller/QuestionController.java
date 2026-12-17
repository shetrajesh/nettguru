
package com.nettguru.springapp.questions.controller;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.nettguru.springapp.questions.dto.CreateClientMessageRequest;
import com.nettguru.springapp.questions.dto.CreateQuestionRequest;
import com.nettguru.springapp.questions.dto.QuestionResponse;
import com.nettguru.springapp.questions.dto.SubmitQuestionAnswerRequest;
import com.nettguru.springapp.questions.entity.QuestionStatusHistory;
import com.nettguru.springapp.questions.service.QuestionService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
public class QuestionController {

    private final QuestionService questionService;

    public QuestionController(QuestionService questionService) {
        this.questionService = questionService;
    }

    // =========================================================
    // ASSOCIATE - CREATE TRANSACTION QUESTION
    // =========================================================

    @PostMapping("/associate/questions")
    public ResponseEntity<QuestionResponse> createTransactionQuestion(
            @Valid @RequestBody CreateQuestionRequest request,
            Authentication authentication) {

        QuestionResponse response =
                questionService.createTransactionQuestion(
                        request, authentication);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // =========================================================
    // ASSOCIATE - GET QUESTIONS
    // =========================================================

    @GetMapping("/associate/questions")
    public ResponseEntity<List<QuestionResponse>> getAssociateQuestions(
            Authentication authentication) {

        return ResponseEntity.ok(
                questionService.getAssociateQuestions(authentication));
    }

    // =========================================================
    // CLIENT - GET QUESTIONS
    // =========================================================

    @GetMapping("/client/questions")
    public ResponseEntity<List<QuestionResponse>> getClientQuestions(
            Authentication authentication) {

        return ResponseEntity.ok(
                questionService.getClientQuestions(authentication));
    }

    // =========================================================
    // CLIENT - SUBMIT TRANSACTION ANSWER
    // =========================================================

    @PostMapping("/client/questions/{id}/answer")
    public ResponseEntity<QuestionResponse> submitAnswer(
            @PathVariable Long id,
            @Valid @RequestBody SubmitQuestionAnswerRequest request,
            Authentication authentication) {

        return ResponseEntity.ok(
                questionService.submitAnswer(
                        id, request, authentication));
    }

    // =========================================================
    // CLIENT - CREATE GENERAL MESSAGE
    // =========================================================

    @PostMapping("/client/questions/message")
    public ResponseEntity<QuestionResponse> createClientMessage(
            @Valid @RequestBody CreateClientMessageRequest request,
            Authentication authentication) {

        QuestionResponse response =
                questionService.createClientMessage(
                        request, authentication);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // =========================================================
    // TEAM - GET UNASSIGNED CLIENT MESSAGES
    // =========================================================

    @GetMapping("/team/questions/unassigned")
    public ResponseEntity<List<QuestionResponse>> getUnassignedMessages(
            Authentication authentication) {

        return ResponseEntity.ok(
                questionService.getUnassignedMessages(authentication));
    }

    // =========================================================
    // TEAM - CLAIM CLIENT MESSAGE
    // =========================================================

    @PostMapping("/team/questions/{id}/claim")
    public ResponseEntity<QuestionResponse> claimClientMessage(
            @PathVariable Long id,
            Authentication authentication) {

        return ResponseEntity.ok(
                questionService.claimClientMessage(id, authentication));
    }

    // =========================================================
    // TEAM - RESPOND TO CLIENT MESSAGE
    // =========================================================

    @PostMapping("/team/questions/{id}/respond")
    public ResponseEntity<QuestionResponse> respondToClientMessage(
            @PathVariable Long id,
            @RequestBody Map<String, String> request,
            Authentication authentication) {

        String responseText = request == null
                ? null
                : request.get("response");

        return ResponseEntity.ok(
                questionService.respondToClientMessage(
                        id, responseText, authentication));
    }

    // =========================================================
    // QUESTIONS - GET STATUS HISTORY
    // =========================================================

    @GetMapping("/questions/{id}/history")
    @Transactional(readOnly = true)
    public ResponseEntity<List<Map<String, Object>>> getQuestionHistory(
            @PathVariable Long id,
            Authentication authentication) {

        List<QuestionStatusHistory> history =
                questionService.getQuestionHistory(id, authentication);

        List<Map<String, Object>> result = history.stream()
                .map(item -> {
                    Map<String, Object> entry = new HashMap<>();

                    entry.put("id", item.getId());
                    entry.put("oldStatus", item.getOldStatus());
                    entry.put("newStatus", item.getNewStatus());
                    entry.put("changedAt", item.getChangedAt());

                    if (item.getChangedBy() != null) {
                        entry.put(
                                "changedBy",
                                item.getChangedBy().getEmail());
                    }

                    return entry;
                })
                .toList();

        return ResponseEntity.ok(result);
    }
}
