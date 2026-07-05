package com.prepwise.prepwise_backend.controller;

import com.prepwise.prepwise_backend.dto.dashboard.DashboardStatsResponse;
import com.prepwise.prepwise_backend.service.TestService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping({"/api/dashboard", "/api/dashboard/"})
public class DashboardController {

    @Autowired
    private TestService testService;

    @GetMapping("/stats")
    public DashboardStatsResponse getStats() {
        return testService.getDashboardStats();
    }
}
