
package com.nettguru.springapp.questions.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.nettguru.springapp.questions.entity.QuestionAnswer;


public interface QuestionAnswerRepository extends JpaRepository<QuestionAnswer, Long> {

    Optional<QuestionAnswer> findByQuestionId(Long questionId);
}
