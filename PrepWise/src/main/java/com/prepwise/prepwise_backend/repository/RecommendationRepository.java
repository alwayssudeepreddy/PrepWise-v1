package com.prepwise.prepwise_backend.repository;

import com.prepwise.prepwise_backend.entity.Recommendation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RecommendationRepository extends JpaRepository<Recommendation, Long> {
    List<Recommendation> findByUserUserIdOrderByCreatedAtDesc(Long userId);
}
