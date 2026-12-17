
package com.nettguru.springapp.questions.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.nettguru.springapp.entity.AdminUser;
import com.nettguru.springapp.entity.Client;
import com.nettguru.springapp.entity.TeamMember;
import com.nettguru.springapp.notifications.service.ClientNotificationService;
import com.nettguru.springapp.questions.dto.CreateClientMessageRequest;
import com.nettguru.springapp.questions.dto.CreateQuestionRequest;
import com.nettguru.springapp.questions.dto.QuestionResponse;
import com.nettguru.springapp.questions.dto.SubmitQuestionAnswerRequest;
import com.nettguru.springapp.questions.entity.ClientQuestion;
import com.nettguru.springapp.questions.entity.QuestionAnswer;
import com.nettguru.springapp.questions.entity.QuestionStatusHistory;
import com.nettguru.springapp.questions.repository.ClientQuestionRepository;
import com.nettguru.springapp.questions.repository.QuestionAnswerRepository;
import com.nettguru.springapp.questions.repository.QuestionStatusHistoryRepository;
import com.nettguru.springapp.repository.AdminUserRepository;
import com.nettguru.springapp.repository.ClientRepository;
import com.nettguru.springapp.repository.TeamMemberRepository;

@Service
@Transactional
public class QuestionService {

    private static final String TRANSACTION_QUESTION =
            "TRANSACTION_QUESTION";

    private static final String CLIENT_MESSAGE = "CLIENT_MESSAGE";

    private static final String NEEDS_CLIENT_ANSWER =
            "NEEDS_CLIENT_ANSWER";

    private static final String ANSWERED = "ANSWERED";

    private static final String OPEN = "OPEN";

    private static final String IN_PROGRESS = "IN_PROGRESS";

    private static final String RESPONDED = "RESPONDED";

    private static final Set<String> ALLOWED_ANSWERS = Set.of(
            "Equipment or supplies",
            "Inventory for resale",
            "Repairs and maintenance",
            "Meals or entertainment",
            "Personal (not business)",
            "Something else"
    );

    private final ClientQuestionRepository questionRepository;
    private final QuestionAnswerRepository answerRepository;
    private final QuestionStatusHistoryRepository historyRepository;
    private final ClientRepository clientRepository;
    private final AdminUserRepository adminUserRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final ClientNotificationService notificationService;

    public QuestionService(
            ClientQuestionRepository questionRepository,
            QuestionAnswerRepository answerRepository,
            QuestionStatusHistoryRepository historyRepository,
            ClientRepository clientRepository,
            AdminUserRepository adminUserRepository,
            TeamMemberRepository teamMemberRepository,
            ClientNotificationService notificationService) {

        this.questionRepository = questionRepository;
        this.answerRepository = answerRepository;
        this.historyRepository = historyRepository;
        this.clientRepository = clientRepository;
        this.adminUserRepository = adminUserRepository;
        this.teamMemberRepository = teamMemberRepository;
        this.notificationService = notificationService;
    }

    // =========================================================
    // CREATE TRANSACTION QUESTION - ASSOCIATE
    // =========================================================

    public QuestionResponse createTransactionQuestion(
            CreateQuestionRequest request,
            Authentication authentication) {

        TeamMember associate = getAuthenticatedAssociate(authentication);

        if (request == null || request.getClientId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Client ID is required.");
        }

        Client client = clientRepository.findById(request.getClientId())
                .filter(c -> !c.isDeleted())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Client not found."));

        verifyAssociateAssignment(client, associate);

        if (request.getTransactionName() == null
                || request.getTransactionName().isBlank()
                || request.getTransactionName().length() > 200) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A valid transaction name is required.");
        }

        if (request.getTransactionDate() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Transaction date is required.");
        }

        if (request.getAmount() == null
                || request.getAmount().signum() < 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A valid transaction amount is required.");
        }

        if (request.getAccountName() != null
                && request.getAccountName().length() > 150) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Account name cannot exceed 150 characters.");
        }

        if (request.getQuestionText() == null
                || request.getQuestionText().isBlank()
                || request.getQuestionText().length() > 1000) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Question text is required and cannot exceed 1000 characters.");
        }

        AdminUser admin = getAuthenticatedAdmin(authentication, "ASSOCIATE");

        ClientQuestion question = new ClientQuestion();

        question.setClient(client);
        question.setCreatedBy(admin);
        question.setQuestionType(TRANSACTION_QUESTION);
        question.setTransactionName(request.getTransactionName().trim());
        question.setTransactionDate(request.getTransactionDate());
        question.setAmount(request.getAmount());
        question.setAccountName(
                request.getAccountName() == null
                        ? null
                        : request.getAccountName().trim());
        question.setQuestionText(request.getQuestionText().trim());
        question.setStatus(NEEDS_CLIENT_ANSWER);

        ClientQuestion saved = questionRepository.save(question);

        recordStatusChange(saved, null, NEEDS_CLIENT_ANSWER, admin);

        // Create an in-app notification for the client.
        String associateName = (
                associate.getFirstName() + " "
                        + associate.getLastName()
        ).trim();

        notificationService.createNotification(
                client,
                "QUESTION_ASKED",
                "New question from your Associate",
                associateName + " has asked a question about transaction: "
                        + saved.getTransactionName(),
                "QUESTION",
                saved.getId()
        );

        return mapQuestion(saved);
    }

    // =========================================================
    // GET CLIENT QUESTIONS - CLIENT
    // =========================================================

    @Transactional(readOnly = true)
    public List<QuestionResponse> getClientQuestions(
            Authentication authentication) {

        Client client = getAuthenticatedClient(authentication);

        return questionRepository
                .findByClientIdOrderByCreatedAtDesc(client.getId())
                .stream()
                .map(this::mapQuestion)
                .toList();
    }

    // =========================================================
    // GET ASSOCIATE QUESTIONS - ASSOCIATE
    // =========================================================

    @Transactional(readOnly = true)
    public List<QuestionResponse> getAssociateQuestions(
            Authentication authentication) {

        TeamMember associate = getAuthenticatedAssociate(authentication);

        List<QuestionResponse> responses = new ArrayList<>();

        for (Client client : clientRepository.findAll()) {

            if (client.isDeleted()
                    || !isAssignedToClient(client, associate)) {
                continue;
            }

            questionRepository
                    .findByClientIdOrderByCreatedAtDesc(client.getId())
                    .stream()
                    .map(this::mapQuestion)
                    .forEach(responses::add);
        }

        return responses;
    }

    // =========================================================
    // SUBMIT TRANSACTION ANSWER - CLIENT
    // =========================================================

    public QuestionResponse submitAnswer(
            Long questionId,
            SubmitQuestionAnswerRequest request,
            Authentication authentication) {

        Client client = getAuthenticatedClient(authentication);

        if (request == null
                || request.getSelectedAnswer() == null
                || request.getSelectedAnswer().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Please select an answer.");
        }

        String selectedAnswer = request.getSelectedAnswer().trim();

        if (!ALLOWED_ANSWERS.contains(selectedAnswer)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Please select one of the six permitted answers.");
        }

        if (request.getAdditionalDetails() != null
                && request.getAdditionalDetails().length() > 1000) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Additional details cannot exceed 1000 characters.");
        }

        ClientQuestion question = questionRepository
                .findByIdAndClientId(questionId, client.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Question not found or access denied."));

        if (!TRANSACTION_QUESTION.equalsIgnoreCase(
                question.getQuestionType())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "This question does not accept transaction answers.");
        }

        if (!NEEDS_CLIENT_ANSWER.equalsIgnoreCase(question.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "This question has already been answered or is no longer open.");
        }

        if (answerRepository.findByQuestionId(questionId).isPresent()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "An answer has already been submitted.");
        }

        QuestionAnswer answer = new QuestionAnswer();

        answer.setQuestion(question);
        answer.setSelectedAnswer(selectedAnswer);
        answer.setAdditionalDetails(
                request.getAdditionalDetails() == null
                        ? null
                        : request.getAdditionalDetails().trim());

        answerRepository.save(answer);

        String oldStatus = question.getStatus();
        question.setStatus(ANSWERED);

        ClientQuestion saved = questionRepository.save(question);

        recordStatusChange(
                saved,
                oldStatus,
                ANSWERED,
                getAuthenticatedAdmin(authentication, "CLIENT"));

        return mapQuestion(saved);
    }

    // =========================================================
    // CREATE GENERAL CLIENT MESSAGE - CLIENT
    // =========================================================

    public QuestionResponse createClientMessage(
            CreateClientMessageRequest request,
            Authentication authentication) {

        Client client = getAuthenticatedClient(authentication);

        if (request == null
                || request.getMessage() == null
                || request.getMessage().isBlank()
                || request.getMessage().length() > 1000) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A message is required and cannot exceed 1000 characters.");
        }

        AdminUser admin = getAuthenticatedAdmin(authentication, "CLIENT");

        ClientQuestion question = new ClientQuestion();

        question.setClient(client);
        question.setCreatedBy(null);
        question.setQuestionType(CLIENT_MESSAGE);
        question.setQuestionText(request.getMessage().trim());
        question.setStatus(OPEN);

        ClientQuestion saved = questionRepository.save(question);

        recordStatusChange(saved, null, OPEN, admin);

        return mapQuestion(saved);
    }

    // =========================================================
    // GET UNASSIGNED CLIENT MESSAGES - TEAM MEMBER
    // =========================================================

    @Transactional(readOnly = true)
    public List<QuestionResponse> getUnassignedMessages(
            Authentication authentication) {

        getAuthenticatedTeamMember(authentication);

        return questionRepository.findAll()
                .stream()
                .filter(q -> CLIENT_MESSAGE.equalsIgnoreCase(
                        q.getQuestionType()))
                .filter(q -> q.getAssignedTo() == null)
                .filter(q -> OPEN.equalsIgnoreCase(q.getStatus()))
                .map(this::mapQuestion)
                .toList();
    }

    // =========================================================
    // PICK UP CLIENT MESSAGE - TEAM MEMBER
    // =========================================================

    public QuestionResponse claimClientMessage(
            Long questionId,
            Authentication authentication) {

        TeamMember teamMember =
                getAuthenticatedTeamMember(authentication);

        ClientQuestion question = questionRepository.findById(questionId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Question not found."));

        if (!CLIENT_MESSAGE.equalsIgnoreCase(question.getQuestionType())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Only general client messages can be picked up here.");
        }

        if (question.getAssignedTo() != null) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This message has already been picked up.");
        }

        if (!OPEN.equalsIgnoreCase(question.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "This message is no longer available.");
        }

        AdminUser admin = getAuthenticatedAdmin(authentication, null);

        question.setAssignedTo(teamMember);

        String oldStatus = question.getStatus();
        question.setStatus(IN_PROGRESS);

        ClientQuestion saved = questionRepository.save(question);

        recordStatusChange(saved, oldStatus, IN_PROGRESS, admin);

        return mapQuestion(saved);
    }

    // =========================================================
    // RESPOND TO CLIENT MESSAGE - ASSIGNED TEAM MEMBER
    // =========================================================

    public QuestionResponse respondToClientMessage(
            Long questionId,
            String responseText,
            Authentication authentication) {

        TeamMember teamMember =
                getAuthenticatedTeamMember(authentication);

        if (responseText == null
                || responseText.isBlank()
                || responseText.length() > 1000) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A response is required and cannot exceed 1000 characters.");
        }

        ClientQuestion question = questionRepository
                .findByIdAndAssignedToId(questionId, teamMember.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Assigned message not found."));

        if (!CLIENT_MESSAGE.equalsIgnoreCase(question.getQuestionType())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Only general client messages can receive a team response.");
        }

        if (!IN_PROGRESS.equalsIgnoreCase(question.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "This message is not awaiting a team response.");
        }

        AdminUser admin = getAuthenticatedAdmin(authentication, null);

        question.setTeamResponse(responseText.trim());
        question.setRespondedAt(LocalDateTime.now());

        String oldStatus = question.getStatus();
        question.setStatus(RESPONDED);

        ClientQuestion saved = questionRepository.save(question);

        recordStatusChange(saved, oldStatus, RESPONDED, admin);

        return mapQuestion(saved);
    }

    // =========================================================
    // GET QUESTION STATUS HISTORY
    // =========================================================

    @Transactional(readOnly = true)
    public List<QuestionStatusHistory> getQuestionHistory(
            Long questionId,
            Authentication authentication) {

        ClientQuestion question = questionRepository.findById(questionId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Question not found."));

        verifyQuestionAccess(question, authentication);

        return historyRepository
                .findByQuestionIdOrderByChangedAtDesc(questionId);
    }

    // =========================================================
    // AUTHENTICATED CLIENT
    // =========================================================

    private Client getAuthenticatedClient(
            Authentication authentication) {

        AdminUser admin = getAuthenticatedAdmin(authentication, "CLIENT");

        return clientRepository
                .findByEmailIgnoreCaseAndDeletedFalse(admin.getEmail())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Active client record not found."));
    }

    // =========================================================
    // AUTHENTICATED ASSOCIATE
    // =========================================================

    private TeamMember getAuthenticatedAssociate(
            Authentication authentication) {

        AdminUser admin = getAuthenticatedAdmin(authentication, "ASSOCIATE");

        TeamMember associate = teamMemberRepository
                .findByEmailIgnoreCase(admin.getEmail())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Associate team member record not found."));

        if (!"ASSOCIATE".equalsIgnoreCase(associate.getRole())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Team member does not have the Associate role.");
        }

        return associate;
    }

    // =========================================================
    // AUTHENTICATED TEAM MEMBER
    // =========================================================

    private TeamMember getAuthenticatedTeamMember(
            Authentication authentication) {

        AdminUser admin = getAuthenticatedAdmin(authentication, null);

        TeamMember teamMember = teamMemberRepository
                .findByEmailIgnoreCase(admin.getEmail())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Team member record not found."));

        String expectedAuthority =
                "ROLE_" + teamMember.getRole().toUpperCase();

        boolean hasRole = authentication.getAuthorities().stream()
                .anyMatch(a -> expectedAuthority.equals(a.getAuthority()));

        if (!hasRole) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You do not have the required team member role.");
        }

        return teamMember;
    }

    // =========================================================
    // AUTHENTICATED ADMIN USER
    // =========================================================

    private AdminUser getAuthenticatedAdmin(
            Authentication authentication,
            String requiredRole) {

        if (authentication == null
                || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName())) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication is required.");
        }

        AdminUser admin = adminUserRepository
                .findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "User account not found."));

        if (!admin.isEnabled()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Your account is disabled.");
        }

        if (requiredRole != null) {

            boolean hasRole = authentication.getAuthorities().stream()
                    .anyMatch(a -> ("ROLE_" + requiredRole)
                            .equalsIgnoreCase(a.getAuthority()));

            if (!hasRole
                    || !requiredRole.equalsIgnoreCase(admin.getRole())) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "You do not have permission to perform this action.");
            }
        }

        return admin;
    }

    // =========================================================
    // ASSOCIATE CLIENT ASSIGNMENT
    // =========================================================

    private void verifyAssociateAssignment(
            Client client,
            TeamMember associate) {

        if (!isAssignedToClient(client, associate)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not assigned to this client.");
        }
    }

    private boolean isAssignedToClient(
            Client client,
            TeamMember associate) {

        String associateName = (
                associate.getFirstName() + " " + associate.getLastName()
        ).trim();

        return matchesName(
                client.getPrimaryAssociate(), associateName)
                || matchesName(
                        client.getBackupAssociate(), associateName);
    }

    private boolean matchesName(
            String assignedName,
            String associateName) {

        return assignedName != null
                && associateName != null
                && assignedName.trim().equalsIgnoreCase(
                        associateName.trim());
    }

    // =========================================================
    // VERIFY QUESTION ACCESS FOR HISTORY
    // =========================================================

    private void verifyQuestionAccess(
            ClientQuestion question,
            Authentication authentication) {

        if (authentication == null
                || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName())) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication is required.");
        }

        if (authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_CLIENT".equals(a.getAuthority()))) {

            Client client = getAuthenticatedClient(authentication);

            if (!Objects.equals(
                    question.getClient().getId(), client.getId())) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "You cannot access this question.");
            }

            return;
        }

        TeamMember associate = getAuthenticatedAssociate(authentication);

        verifyAssociateAssignment(question.getClient(), associate);
    }

    // =========================================================
    // RECORD STATUS HISTORY
    // =========================================================

    private void recordStatusChange(
            ClientQuestion question,
            String oldStatus,
            String newStatus,
            AdminUser changedBy) {

        QuestionStatusHistory history = new QuestionStatusHistory();

        history.setQuestion(question);
        history.setOldStatus(oldStatus);
        history.setNewStatus(newStatus);
        history.setChangedBy(changedBy);

        historyRepository.save(history);
    }

    // =========================================================
    // MAP QUESTION RESPONSE
    // =========================================================

    private QuestionResponse mapQuestion(ClientQuestion question) {

        QuestionResponse response = new QuestionResponse();

        response.setId(question.getId());
        response.setClientId(question.getClient().getId());
        response.setClientName(question.getClient().getDisplayName());

        response.setQuestionType(question.getQuestionType());

        response.setTransactionName(question.getTransactionName());
        response.setTransactionDate(question.getTransactionDate());
        response.setAmount(question.getAmount());
        response.setAccountName(question.getAccountName());

        response.setQuestionText(question.getQuestionText());
        response.setStatus(question.getStatus());

        response.setCreatedAt(question.getCreatedAt());

        response.setTeamResponse(question.getTeamResponse());
        response.setRespondedAt(question.getRespondedAt());

        TeamMember assignedTo = question.getAssignedTo();

        if (assignedTo != null) {
            response.setAssignedToId(assignedTo.getId());
            response.setAssignedToName(
                    assignedTo.getFirstName() + " "
                            + assignedTo.getLastName());
        }

        answerRepository.findByQuestionId(question.getId())
                .ifPresent(answer -> {
                    response.setSelectedAnswer(answer.getSelectedAnswer());
                    response.setAdditionalDetails(
                            answer.getAdditionalDetails());
                    response.setAnsweredAt(answer.getAnsweredAt());
                });

        return response;
    }
}
