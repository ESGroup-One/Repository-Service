package bt.edu.gcit.repositoryservice.dto;

import bt.edu.gcit.repositoryservice.entity.Course;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class CourseRecommendationResponse {
    private Course course;
    private double meritScore;
}
