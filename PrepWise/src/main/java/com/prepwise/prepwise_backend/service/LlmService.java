package com.prepwise.prepwise_backend.service;

import com.prepwise.prepwise_backend.entity.Question;
import com.prepwise.prepwise_backend.entity.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;

@Service
public class LlmService {

    @Value("${groq.api.key:}")
    private String apiKey;

    private final RestTemplate restTemplate = new RestTemplate();

    public String generateReport(Test test) {
        String prompt = buildPrompt(test);

        if (apiKey != null && !apiKey.trim().isEmpty() && !apiKey.equals("YOUR_SECRET_KEY")) {
            try {
                String url = "https://api.groq.com/openai/v1/chat/completions";

                HttpHeaders headers = new HttpHeaders();
                headers.setContentType(MediaType.APPLICATION_JSON);
                headers.setBearerAuth(apiKey);

                Map<String, Object> requestBody = new java.util.HashMap<>();
                requestBody.put("model", "llama-3.3-70b-versatile");
                
                Map<String, String> message = new java.util.HashMap<>();
                message.put("role", "user");
                message.put("content", prompt);
                requestBody.put("messages", List.of(message));

                HttpEntity<Map<String, Object>> entity = new HttpEntity<>(requestBody, headers);
                Map response = restTemplate.postForObject(url, entity, Map.class);

                if (response != null && response.containsKey("choices")) {
                    List<?> choices = (List<?>) response.get("choices");
                    if (choices != null && !choices.isEmpty()) {
                        Map<?, ?> firstChoice = (Map<?, ?>) choices.get(0);
                        if (firstChoice != null && firstChoice.containsKey("message")) {
                            Map<?, ?> messageObj = (Map<?, ?>) firstChoice.get("message");
                            if (messageObj != null && messageObj.containsKey("content")) {
                                return (String) messageObj.get("content");
                            }
                        }
                    }
                }
            } catch (Exception e) {
                System.err.println(
                        "[LlmService] Failed to fetch report from Groq API, falling back to local generation. Error: "
                                + e.getMessage());
            }
        }

        // Fallback to local mock report generation
        return generateLocalReport(test);
    }

    private String buildPrompt(Test test) {
        StringBuilder sb = new StringBuilder();
        sb.append("Please analyze the following test and generate a detailed solutions report in markdown.\n\n");
        sb.append("Topic: ").append(test.getTopic().getTopicName()).append("\n");
        sb.append("User Score: ").append(test.getScore()).append(" / ").append(test.getQuestions().size())
                .append("\n\n");
        sb.append("Questions details:\n");

        int index = 1;
        for (Question q : test.getQuestions()) {
            sb.append("Question ").append(index++).append(": ").append(q.getQuestionText()).append("\n");
            sb.append("  Option A: ").append(q.getOptionA()).append("\n");
            sb.append("  Option B: ").append(q.getOptionB()).append("\n");
            sb.append("  Option C: ").append(q.getOptionC()).append("\n");
            sb.append("  Option D: ").append(q.getOptionD()).append("\n");
            sb.append("  Correct Option: ").append(q.getCorrectOption()).append("\n");
            Character userAnswer = (test.getAnswers() != null) ? test.getAnswers().get(q.getQuestionId()) : null;
            sb.append("  User Answered: ").append(userAnswer != null ? userAnswer : "Not Answered").append("\n");
            sb.append("  Explanation: ")
                    .append(q.getExplanation() != null ? q.getExplanation() : "No explanation provided").append("\n\n");
        }

        sb.append("Provide comments on incorrect questions and general feedback for improvement.");
        return sb.toString();
    }

    public String generateQuestionExplanation(Question question) {
        if (apiKey == null || apiKey.trim().isEmpty() || apiKey.equals("YOUR_SECRET_KEY")) {
            return null;
        }
        try {
            String url = "https://api.groq.com/openai/v1/chat/completions";

            String prompt = String.format(
                    "Provide a concise, clear, and mathematically/logically correct explanation for the following multiple-choice question. "
                            +
                            "Do not include the question text or options in your response, just the explanation itself.\n\n"
                            +
                            "Question: %s\n" +
                            "Option A: %s\n" +
                            "Option B: %s\n" +
                            "Option C: %s\n" +
                            "Option D: %s\n" +
                            "Correct Option: %s\n\n" +
                            "Explanation:",
                    question.getQuestionText(),
                    question.getOptionA(),
                    question.getOptionB(),
                    question.getOptionC(),
                    question.getOptionD(),
                    question.getCorrectOption());

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(apiKey);

            Map<String, Object> requestBody = new java.util.HashMap<>();
            requestBody.put("model", "llama-3.3-70b-versatile");
            
            Map<String, String> message = new java.util.HashMap<>();
            message.put("role", "user");
            message.put("content", prompt);
            requestBody.put("messages", List.of(message));

            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(requestBody, headers);
            Map response = restTemplate.postForObject(url, entity, Map.class);

            if (response != null && response.containsKey("choices")) {
                List<?> choices = (List<?>) response.get("choices");
                if (choices != null && !choices.isEmpty()) {
                    Map<?, ?> firstChoice = (Map<?, ?>) choices.get(0);
                    if (firstChoice != null && firstChoice.containsKey("message")) {
                        Map<?, ?> messageObj = (Map<?, ?>) firstChoice.get("message");
                        if (messageObj != null && messageObj.containsKey("content")) {
                            return ((String) messageObj.get("content")).trim();
                        }
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("[LlmService] Failed to generate explanation for question ID " + question.getQuestionId()
                    + ": " + e.getMessage());
        }
        return null;
    }

    private String generateLocalReport(Test test) {
        StringBuilder sb = new StringBuilder();
        String topicName = test.getTopic().getTopicName();
        int total = test.getQuestions().size();
        int score = test.getScore() != null ? test.getScore() : 0;
        double percentage = total > 0 ? ((double) score / total) * 100 : 0;

        sb.append("# AI Performance Report & Solution Analysis\n\n");
        sb.append("**Topic:** ").append(topicName).append("\n");
        sb.append("**Overall Score:** ").append(score).append(" / ").append(total)
                .append(String.format(" (%.1f%%)\n\n", percentage));
        sb.append("---\n\n");
        sb.append("## Question-by-Question Solution Breakdown\n\n");

        int index = 1;
        for (Question q : test.getQuestions()) {
            sb.append("### Question ").append(index++).append(": ").append(q.getQuestionText()).append("\n\n");
            sb.append("* **Option A:** ").append(q.getOptionA()).append("\n");
            sb.append("* **Option B:** ").append(q.getOptionB()).append("\n");
            sb.append("* **Option C:** ").append(q.getOptionC()).append("\n");
            sb.append("* **Option D:** ").append(q.getOptionD()).append("\n\n");

            Character userAns = (test.getAnswers() != null) ? test.getAnswers().get(q.getQuestionId()) : null;
            boolean isCorrect = userAns != null
                    && Character.toUpperCase(userAns) == Character.toUpperCase(q.getCorrectOption());

            sb.append("* **Correct Option:** `").append(q.getCorrectOption()).append("`\n");
            sb.append("* **Your Selection:** `").append(userAns != null ? userAns : "Not Answered").append("` ");
            if (userAns == null) {
                sb.append("(Skipped)\n");
            } else if (isCorrect) {
                sb.append("(Correct)\n");
            } else {
                sb.append("(Incorrect)\n");
            }

            sb.append("\n**Explanation:**\n");
            if (q.getExplanation() != null && !q.getExplanation().trim().isEmpty()) {
                sb.append(q.getExplanation());
            } else {
                sb.append("WE will get this option sooon");
            }
            sb.append("\n\n---\n\n");
        }

        sb.append("## Performance Evaluation\n\n");
        if (percentage >= 85) {
            sb.append("### Excellent Work! \n");
            sb.append(
                    "You have mastered this topic. You have a solid grasp of the concepts and are ready to move on to the next chapter.");
        } else if (percentage >= 60) {
            sb.append("### Good effort! \n");
            sb.append(
                    "You have a decent foundation in this topic, but there is still room for improvement. Review the explanations for the questions you got wrong to reinforce your understanding.");
        } else {
            sb.append("### Focus and Review Needed\n");
            sb.append(
                    "It looks like you struggled with several core concepts in this topic. We recommend re-reading the corresponding chapter study materials and re-taking a test on this topic.");
        }

        return sb.toString();
    }
}
