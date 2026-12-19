package com.nhom5.toeicbackend.dao;

import com.nhom5.toeicbackend.model.Question;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface QuestionDAO {

    List<Question> getAllQuestions();

    List<Question> findByFilters(String part, Integer topicId, Integer levelId);

    List<Question> findPublicBankByFilters(Integer topicId, Integer levelId);

    List<Question> findPublicBankByFilters(String part, Integer topicId, Integer levelId);

    Optional<Question> findPublicQuestionById(int id);

    List<Question> findQuestionsForExamFiltered(int examId, String skill, List<String> parts, Integer topicId, Integer levelId);

    List<Map<String, Object>> findAdminQuestionsPaged(
            String search, String skill, String part, Integer topicId, Integer levelId, String questionType, int limit, int offset);

    long countAdminQuestions(
            String search, String skill, String part, Integer topicId, Integer levelId, String questionType);

    Question getQuestionById(int id);

    Optional<Question> findRawById(int id);

    Optional<Question> findByQuestionCode(String questionCode);

    boolean isLinkedToAnyExam(int questionId);

    List<Map<String, Object>> findLinkedExams(int questionId);

    boolean unlinkFromUnusedExam(int questionId, int examId);

    boolean addQuestion(Question q, int examId);

    Question addQuestionFull(Question q, Integer examId);

    boolean updateQuestion(Question q);

    boolean updateQuestionFull(Question q, boolean updateExamLink);

    boolean deleteQuestion(int id);

    boolean hasExamResults(int questionId);

    List<Question> getCAUHOI(int examId);

    List<Map<String, Object>> findAdminExamQuestions(int examId);

    List<Integer> findExamQuestionIds(int examId);

    void replaceExamQuestions(int examId, List<Integer> orderedQuestionIds);

    void appendQuestionsToExam(int examId, List<Integer> newQuestionIds);

    boolean removeQuestionFromExamAndReindex(int examId, int questionId);

    Optional<String> getDAPAN(int questionId);
}
