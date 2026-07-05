package com.prepwise.prepwise_backend.controller;

import com.prepwise.prepwise_backend.entity.Recommendation;
import com.prepwise.prepwise_backend.entity.User;
import com.prepwise.prepwise_backend.repository.RecommendationRepository;
import com.prepwise.prepwise_backend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping({"/api/recommendations", "/api/recommendations/"})
public class RecommendationController {

    @Autowired
    private RecommendationRepository recommendationRepo;

    @Autowired
    private UserRepository userRepo;

    @GetMapping
    public List<Recommendation> getRecommendations() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userRepo.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("User not found"));

        return recommendationRepo.findByUserUserIdOrderByCreatedAtDesc(user.getUserId());
    }
}
