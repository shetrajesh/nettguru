
package com.nettguru.springapp.questions.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.nettguru.springapp.questions.entity.ClientQuestion;

public interface ClientQuestionRepository
        extends JpaRepository<ClientQuestion, Long> {

    List<ClientQuestion> findByClientIdOrderByCreatedAtDesc(
            Long clientId);

    List<ClientQuestion> findByAssignedToIdOrderByCreatedAtDesc(
            Long assignedToId);

    Optional<ClientQuestion> findByIdAndClientId(
            Long id,
            Long clientId);

    Optional<ClientQuestion> findByIdAndAssignedToId(
            Long id,
            Long assignedToId);
}
