
package com.nettguru.springapp.questions.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.nettguru.springapp.questions.entity.QuestionStatusHistory;

public interface QuestionStatusHistoryRepository extends JpaRepository<QuestionStatusHistory, Long> {

    List<QuestionStatusHistory> findByQuestionIdOrderByChangedAtDesc(Long questionId);
}
