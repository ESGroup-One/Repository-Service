package bt.edu.gcit.repositoryservice.controller;

import bt.edu.gcit.repositoryservice.dto.CourseRecommendationResponse;
import bt.edu.gcit.repositoryservice.service.RecommendationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/recommendations")
public class RecommendationController {

    @Autowired
    private RecommendationService recommendationService;

    @GetMapping("/student/{studentId}")
    public ResponseEntity<List<CourseRecommendationResponse>> getCourseRecommendations(@PathVariable String studentId) {
        List<CourseRecommendationResponse> recommendations = recommendationService.getTop10Recommendations(studentId);
        return ResponseEntity.ok(recommendations);
    }
}
