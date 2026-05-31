package bt.edu.gcit.repositoryservice.controller;

import bt.edu.gcit.repositoryservice.entity.Application;
import bt.edu.gcit.repositoryservice.service.DashboardAnalyticsService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/analytics")
public class DashboardAnalyticsController {

    @Autowired
    private DashboardAnalyticsService analyticsService;

    @GetMapping("/superadmin")
    public ResponseEntity<Map<String, Object>> getSuperAdminDashboardData() {
        return ResponseEntity.ok(analyticsService.getSuperAdminAnalytics());
    }

    @GetMapping("/admin")
    public ResponseEntity<Map<String, Object>> getAdminDashboardData(
            @RequestHeader("Authorization") String token) {
        return ResponseEntity.ok(analyticsService.getAdminAnalytics(token));
    }

    @GetMapping("/admin/recent-applications")
    public ResponseEntity<List<Application>> getRecentApplications(
            @RequestHeader("Authorization") String token) {
        List<Application> recentApps = analyticsService.getRecentAdminApplications(token);
        return ResponseEntity.ok(recentApps);
    }
}