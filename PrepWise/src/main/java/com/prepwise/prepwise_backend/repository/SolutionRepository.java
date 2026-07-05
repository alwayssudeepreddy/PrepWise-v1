package com.prepwise.prepwise_backend.repository;

import com.prepwise.prepwise_backend.entity.Solution;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SolutionRepository extends JpaRepository<Solution, Long> {
    Optional<Solution> findByTestTestId(Long testId);
}
