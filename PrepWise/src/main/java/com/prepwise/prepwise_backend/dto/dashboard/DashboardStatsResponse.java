package com.prepwise.prepwise_backend.dto.dashboard;

import lombok.*;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString
public class DashboardStatsResponse {
    private Long totalQuestionsInDb;
    private Long totalQuestionsSolved;
    private Long totalQuestionsCorrect;
    private Integer currentStreak;
    private List<SubjectProgressDto> subjectProgress;
    private Map<String, Integer> dailyActivity;
    private List<WeakTopicDto> weakestTopics;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @ToString
    public static class SubjectProgressDto {
        private Long subjectId;
        private String subjectName;
        private Integer totalQuestions;
        private Integer solvedQuestions;
        private Double accuracy;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @ToString
    public static class WeakTopicDto {
        private Long topicId;
        private String topicName;
        private Double accuracy;
    }
}
