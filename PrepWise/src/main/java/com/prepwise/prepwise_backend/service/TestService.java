package com.prepwise.prepwise_backend.service;

import com.prepwise.prepwise_backend.dto.question.QuestionResponse;
import com.prepwise.prepwise_backend.dto.test.TestResponse;
import com.prepwise.prepwise_backend.dto.test.TestSubmitRequest;
import com.prepwise.prepwise_backend.dto.test.TopicProgressResponse;
import com.prepwise.prepwise_backend.dto.test.TestReportResponse;
import com.prepwise.prepwise_backend.dto.dashboard.DashboardStatsResponse;
import com.prepwise.prepwise_backend.entity.Question;
import com.prepwise.prepwise_backend.entity.Test;
import com.prepwise.prepwise_backend.entity.Topic;
import com.prepwise.prepwise_backend.entity.TopicProgress;
import com.prepwise.prepwise_backend.entity.User;
import com.prepwise.prepwise_backend.entity.Solution;
import com.prepwise.prepwise_backend.entity.Recommendation;
import com.prepwise.prepwise_backend.entity.Subject;
import com.prepwise.prepwise_backend.repository.QuestionRepository;
import com.prepwise.prepwise_backend.repository.TestRepository;
import com.prepwise.prepwise_backend.repository.TopicProgressRepository;
import com.prepwise.prepwise_backend.repository.TopicRepository;
import com.prepwise.prepwise_backend.repository.UserRepository;
import com.prepwise.prepwise_backend.repository.SolutionRepository;
import com.prepwise.prepwise_backend.repository.RecommendationRepository;
import com.prepwise.prepwise_backend.repository.SubjectRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class TestService {

    @Autowired
    private TestRepository testRepo;

    @Autowired
    private TopicRepository topicRepo;

    @Autowired
    private QuestionRepository questionRepo;

    @Autowired
    private TopicProgressRepository topicProgressRepo;

    @Autowired
    private UserRepository userRepo;

    @Autowired
    private SolutionRepository solutionRepo;

    @Autowired
    private RecommendationRepository recommendationRepo;

    @Autowired
    private SubjectRepository subjectRepo;

    @Autowired
    private LlmService llmService;

    private static class ReviewOutcome {
        private final Topic topic;
        private final boolean correct;

        public ReviewOutcome(Topic topic, boolean correct) {
            this.topic = topic;
            this.correct = correct;
        }

        public Topic getTopic() {
            return topic;
        }

        public boolean isCorrect() {
            return correct;
        }
    }

    public TestResponse generateTest(Long topicId) {

         System.out.println("CALLED HERE");
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userRepo.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("User not found"));

        Topic topic = topicRepo.findById(topicId)
                .orElseThrow(() -> new RuntimeException("Topic not found"));

        // 1. Fetch all questions for the current topic
        List<Question> allTopicQuestions = questionRepo.findByTopicTopicId(topicId);
        if (allTopicQuestions.isEmpty()) {
            throw new RuntimeException("No questions found for this topic");
        }

        // 2. Separate into priority and random groups
        List<Question> priorityQuestions = new ArrayList<>();
        List<Question> randomQuestions = new ArrayList<>();
        for (Question q : allTopicQuestions) {
            if (q.getPriority() != null) {
                priorityQuestions.add(q);
            } else {
                randomQuestions.add(q);
            }
        }

        // 3. Sort priority questions descending, and shuffle random questions
        priorityQuestions.sort((q1, q2) -> q2.getPriority().compareTo(q1.getPriority()));
        Collections.shuffle(randomQuestions);

        // 4. Combine them and take first 15 questions
        List<Question> orderedTopicQuestions = new ArrayList<>(priorityQuestions);
        orderedTopicQuestions.addAll(randomQuestions);

        int targetMainCount = Math.min(15, orderedTopicQuestions.size());
        List<Question> testQuestions = new ArrayList<>(orderedTopicQuestions.subList(0, targetMainCount));

        // 5. Next 5 questions: check other topics the user has solved questions from, according to topic weightage
        List<TopicProgress> allProgress = topicProgressRepo.findByUserUserId(user.getUserId());
        List<Topic> solvedTopics = new ArrayList<>();
        for (TopicProgress progress : allProgress) {
            // Exclude current topic from review
            if (!progress.getTopic().getTopicId().equals(topicId)) {
                boolean hasSolved = false;
                if (progress.getQuestionStatus() != null) {
                    for (Boolean isCorrect : progress.getQuestionStatus().values()) {
                        if (Boolean.TRUE.equals(isCorrect)) {
                            hasSolved = true;
                            break;
                        }
                    }
                }
                if (hasSolved) {
                    solvedTopics.add(progress.getTopic());
                }
            }
        }

        if (!solvedTopics.isEmpty()) {
            // Compute total weightage
            int totalWeightage = 0;
            for (Topic t : solvedTopics) {
                int w = t.getWeightage() != null ? t.getWeightage() : 1;
                totalWeightage += Math.max(1, w);
            }

            if (totalWeightage > 0) {
                Set<Long> alreadySelectedIds = new HashSet<>();
                for (Question q : testQuestions) {
                    alreadySelectedIds.add(q.getQuestionId());
                }

                Random rand = new Random();
                List<Question> reviewQuestions = new ArrayList<>();
                for (int i = 0; i < 5; i++) {
                    int r = rand.nextInt(totalWeightage) + 1;
                    int cumulativeSum = 0;
                    Topic selectedTopic = null;
                    for (Topic t : solvedTopics) {
                        int w = t.getWeightage() != null ? t.getWeightage() : 1;
                        cumulativeSum += Math.max(1, w);
                        if (r <= cumulativeSum) {
                            selectedTopic = t;
                            break;
                        }
                    }

                    if (selectedTopic != null) {
                        List<Question> topicQs = questionRepo.findByTopicTopicId(selectedTopic.getTopicId());
                        if (topicQs != null && !topicQs.isEmpty()) {
                            List<Question> availableQs = new ArrayList<>();
                            for (Question q : topicQs) {
                                if (!alreadySelectedIds.contains(q.getQuestionId())) {
                                    availableQs.add(q);
                                }
                            }

                            Question chosenQ = null;
                            if (!availableQs.isEmpty()) {
                                chosenQ = availableQs.get(rand.nextInt(availableQs.size()));
                            } else {
                                chosenQ = topicQs.get(rand.nextInt(topicQs.size()));
                            }

                            if (chosenQ != null) {
                                reviewQuestions.add(chosenQ);
                                alreadySelectedIds.add(chosenQ.getQuestionId());
                            }
                        }
                    }
                }
                testQuestions.addAll(reviewQuestions);
            }
        }

        // Create and save Test
        Test test = Test.builder()
                .user(user)
                .topic(topic)
                .questions(testQuestions)
                .score(0)
                .completed(false)
                .build();

        Test savedTest = testRepo.save(test);
        return mapToResponse(savedTest);
    }

    public TestResponse submitTest(Long testId, TestSubmitRequest request) {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userRepo.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("User not found"));

        Test test = testRepo.findById(testId)
                .orElseThrow(() -> new RuntimeException("Test not found"));

        if (test.getCompleted()) {
            throw new RuntimeException("Test already submitted");
        }

        // Verify the user owns the test
        if (!test.getUser().getUserId().equals(user.getUserId())) {
            throw new RuntimeException("Unauthorized submission");
        }

        TopicProgress progress = topicProgressRepo.findByUserUserIdAndTopicTopicId(user.getUserId(), test.getTopic().getTopicId())
                .orElseGet(() -> TopicProgress.builder()
                        .user(user)
                        .topic(test.getTopic())
                        .questionStatus(new HashMap<>())
                        .build());

        int score = 0;
        Map<Long, Character> submittedAnswers = request.getAnswers() != null ? request.getAnswers() : new HashMap<>();

        for (Question question : test.getQuestions()) {
            Long qId = question.getQuestionId();
            Character submittedOption = submittedAnswers.get(qId);
            
            if (submittedOption != null) {
                // Ignore case comparison
                boolean isCorrect = Character.toUpperCase(submittedOption) == Character.toUpperCase(question.getCorrectOption());
                progress.getQuestionStatus().put(qId, isCorrect);
                if (isCorrect) {
                    score++;
                }
            } else {
                // If they didn't answer, record as incorrect
                progress.getQuestionStatus().put(qId, false);
            }
        }

        // Save progress and update test
        topicProgressRepo.save(progress);

        test.setScore(score);
        test.setCompleted(true);
        test.setAnswers(submittedAnswers);
        Test updatedTest = testRepo.save(test);

        // Analyze review questions performance for recommendations
        try {
            List<Test> completedTests = testRepo.findByUserUserIdAndCompletedTrueOrderByCreatedAtDesc(user.getUserId());
            List<ReviewOutcome> reviewOutcomes = new ArrayList<>();

            for (Test completedTest : completedTests) {
                Long testTopicId = completedTest.getTopic().getTopicId();
                Map<Long, Character> answers = completedTest.getAnswers() != null ? completedTest.getAnswers() : new HashMap<>();
                
                for (Question q : completedTest.getQuestions()) {
                    Long qTopicId = q.getTopic().getTopicId();
                    if (!qTopicId.equals(testTopicId)) {
                        Character userOption = answers.get(q.getQuestionId());
                        if (userOption != null) {
                            boolean isCorrect = Character.toUpperCase(userOption) == Character.toUpperCase(q.getCorrectOption());
                            reviewOutcomes.add(new ReviewOutcome(q.getTopic(), isCorrect));
                            if (reviewOutcomes.size() >= 10) {
                                break;
                            }
                        }
                    }
                }
                if (reviewOutcomes.size() >= 10) {
                    break;
                }
            }

            if (reviewOutcomes.size() > 0) {
                long correctCount = reviewOutcomes.stream().filter(ReviewOutcome::isCorrect).count();
                double accuracy = ((double) correctCount / reviewOutcomes.size()) * 100;
                if (accuracy < 70.0) {
                    Set<String> incorrectTopics = new HashSet<>();
                    for (ReviewOutcome outcome : reviewOutcomes) {
                        if (!outcome.isCorrect()) {
                            incorrectTopics.add(outcome.getTopic().getTopicName());
                        }
                    }
                    
                    String message = String.format("Your recent accuracy on review questions is %.1f%% (less than 70%%). We recommend reviewing the following topics: %s.", 
                            accuracy, String.join(", ", incorrectTopics));
                    
                    Recommendation rec = Recommendation.builder()
                            .user(user)
                            .message(message)
                            .createdAt(LocalDateTime.now())
                            .build();
                    recommendationRepo.save(rec);
                }
            }
        } catch (Exception e) {
            System.err.println("[Recommendation] Error during review question performance check: " + e.getMessage());
        }

        return mapToResponse(updatedTest);
    }

    public TopicProgressResponse getTopicProgress(Long topicId) {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userRepo.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("User not found"));

        Topic topic = topicRepo.findById(topicId)
                .orElseThrow(() -> new RuntimeException("Topic not found"));

        TopicProgress progress = topicProgressRepo.findByUserUserIdAndTopicTopicId(user.getUserId(), topicId)
                .orElse(null);

        Map<Long, Boolean> statusMap = (progress != null && progress.getQuestionStatus() != null) 
                ? progress.getQuestionStatus() 
                : new HashMap<>();

        return TopicProgressResponse.builder()
                .topicId(topicId)
                .topicName(topic.getTopicName())
                .questionStatus(statusMap)
                .build();
    }

    public TestReportResponse getOrCreateTestReport(Long testId) {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userRepo.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("User not found"));

        Test test = testRepo.findById(testId)
                .orElseThrow(() -> new RuntimeException("Test not found"));

        if (!test.getUser().getUserId().equals(user.getUserId())) {
            throw new RuntimeException("Unauthorized access to test report");
        }

        if (!Boolean.TRUE.equals(test.getCompleted())) {
            throw new RuntimeException("Test is not completed yet");
        }

        Solution solution = solutionRepo.findByTestTestId(testId).orElse(null);
        if (solution == null) {
            for (Question q : test.getQuestions()) {
                if (q.getExplanation() == null || q.getExplanation().trim().isEmpty()) {
                    String generatedExplanation = llmService.generateQuestionExplanation(q);
                    if (generatedExplanation != null && !generatedExplanation.trim().isEmpty()) {
                        q.setExplanation(generatedExplanation);
                        questionRepo.save(q);
                    }
                }
            }

            String reportContent = llmService.generateReport(test);
            solution = Solution.builder()
                    .test(test)
                    .content(reportContent)
                    .build();
            solutionRepo.save(solution);
        }

        return TestReportResponse.builder()
                .testId(testId)
                .score(test.getScore())
                .totalQuestions(test.getQuestions().size())
                .report(solution.getContent())
                .build();
    }

    private TestResponse mapToResponse(Test test) {
        List<QuestionResponse> questionResponses = test.getQuestions().stream()
                .map(this::mapQuestionToResponse)
                .toList();

        return TestResponse.builder()
                .testId(test.getTestId())
                .topicId(test.getTopic().getTopicId())
                .topicName(test.getTopic().getTopicName())
                .questions(questionResponses)
                .score(test.getScore())
                .completed(test.getCompleted())
                .createdAt(test.getCreatedAt())
                .build();
    }

    private QuestionResponse mapQuestionToResponse(Question question) {
        return QuestionResponse.builder()
                .questionId(question.getQuestionId())
                .topicId(question.getTopic().getTopicId())
                .topicName(question.getTopic().getTopicName())
                .questionText(question.getQuestionText())
                .optionA(question.getOptionA())
                .optionB(question.getOptionB())
                .optionC(question.getOptionC())
                .optionD(question.getOptionD())
                .build();
    }

    public DashboardStatsResponse getDashboardStats() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userRepo.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("User not found"));

        long totalQuestionsInDb = questionRepo.count();

        List<TopicProgress> allProgress = topicProgressRepo.findByUserUserId(user.getUserId());
        Set<Long> uniqueSolvedIds = new HashSet<>();
        Set<Long> uniqueCorrectIds = new HashSet<>();
        for (TopicProgress progress : allProgress) {
            if (progress.getQuestionStatus() != null) {
                for (Map.Entry<Long, Boolean> entry : progress.getQuestionStatus().entrySet()) {
                    uniqueSolvedIds.add(entry.getKey());
                    if (Boolean.TRUE.equals(entry.getValue())) {
                        uniqueCorrectIds.add(entry.getKey());
                    }
                }
            }
        }
        long totalQuestionsSolved = uniqueSolvedIds.size();
        long totalQuestionsCorrect = uniqueCorrectIds.size();

        // Calculate Streak
        List<Test> completedTests = testRepo.findByUserUserIdAndCompletedTrueOrderByCreatedAtDesc(user.getUserId());
        int currentStreak = 0;
        if (!completedTests.isEmpty()) {
            Set<LocalDate> uniqueDates = new TreeSet<>(Collections.reverseOrder());
            for (Test t : completedTests) {
                if (t.getCreatedAt() != null) {
                    uniqueDates.add(t.getCreatedAt().toLocalDate());
                }
            }
            
            LocalDate today = LocalDate.now();
            LocalDate yesterday = today.minusDays(1);
            
            if (uniqueDates.contains(today) || uniqueDates.contains(yesterday)) {
                LocalDate checkDate = uniqueDates.contains(today) ? today : yesterday;
                while (uniqueDates.contains(checkDate)) {
                    currentStreak++;
                    checkDate = checkDate.minusDays(1);
                }
            }
        }

        // Daily Activity Map (YYYY-MM-DD -> Question Count)
        Map<String, Integer> dailyActivity = new HashMap<>();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        for (Test t : completedTests) {
            if (t.getCreatedAt() != null) {
                String dateStr = t.getCreatedAt().format(formatter);
                dailyActivity.put(dateStr, dailyActivity.getOrDefault(dateStr, 0) + t.getQuestions().size());
            }
        }

        // Subject-wise Progress
        List<Subject> subjects = subjectRepo.findAll();
        List<Question> allQuestions = questionRepo.findAll();
        Map<Long, List<Question>> questionsBySubject = new HashMap<>();
        for (Question q : allQuestions) {
            try {
                Long subId = q.getTopic().getChapter().getUnit().getSubject().getSubjectId();
                questionsBySubject.computeIfAbsent(subId, k -> new ArrayList<>()).add(q);
            } catch (NullPointerException e) {
                // Ignore questions with incomplete subject mappings
            }
        }

        List<DashboardStatsResponse.SubjectProgressDto> subjectProgress = new ArrayList<>();
        for (Subject subject : subjects) {
            List<Question> subQs = questionsBySubject.getOrDefault(subject.getSubjectId(), new ArrayList<>());
            int totalQs = subQs.size();
            int solvedQs = 0;
            int correctQs = 0;
            for (Question q : subQs) {
                if (uniqueSolvedIds.contains(q.getQuestionId())) {
                    solvedQs++;
                    if (uniqueCorrectIds.contains(q.getQuestionId())) {
                        correctQs++;
                    }
                }
            }
            double accuracy = solvedQs > 0 ? ((double) correctQs / solvedQs) * 100 : 0.0;
            subjectProgress.add(DashboardStatsResponse.SubjectProgressDto.builder()
                    .subjectId(subject.getSubjectId())
                    .subjectName(subject.getSubjectName())
                    .totalQuestions(totalQs)
                    .solvedQuestions(solvedQs)
                    .accuracy(accuracy)
                    .build());
        }

        // Weakest Topics (top 3 with accuracy < 60%)
        List<DashboardStatsResponse.WeakTopicDto> weakestTopics = new ArrayList<>();
        for (TopicProgress progress : allProgress) {
            if (progress.getQuestionStatus() != null && !progress.getQuestionStatus().isEmpty()) {
                long attempted = progress.getQuestionStatus().size();
                long correct = progress.getQuestionStatus().values().stream().filter(Boolean.TRUE::equals).count();
                double acc = ((double) correct / attempted) * 100;
                
                if (acc < 60.0) {
                    weakestTopics.add(DashboardStatsResponse.WeakTopicDto.builder()
                            .topicId(progress.getTopic().getTopicId())
                            .topicName(progress.getTopic().getTopicName())
                            .accuracy(acc)
                            .build());
                }
            }
        }
        weakestTopics.sort(Comparator.comparingDouble(DashboardStatsResponse.WeakTopicDto::getAccuracy));
        if (weakestTopics.size() > 3) {
            weakestTopics = weakestTopics.subList(0, 3);
        }

        return DashboardStatsResponse.builder()
                .totalQuestionsInDb(totalQuestionsInDb)
                .totalQuestionsSolved(totalQuestionsSolved)
                .totalQuestionsCorrect(totalQuestionsCorrect)
                .currentStreak(currentStreak)
                .subjectProgress(subjectProgress)
                .dailyActivity(dailyActivity)
                .weakestTopics(weakestTopics)
                .build();
    }
}
