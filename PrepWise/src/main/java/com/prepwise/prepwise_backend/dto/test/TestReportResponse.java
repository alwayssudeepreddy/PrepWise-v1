package com.prepwise.prepwise_backend.dto.test;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TestReportResponse {
    private Long testId;
    private Integer score;
    private Integer totalQuestions;
    private String report;
}
