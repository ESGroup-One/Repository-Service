package bt.edu.gcit.repositoryservice.service;

import bt.edu.gcit.repositoryservice.dao.CourseRepository;
import bt.edu.gcit.repositoryservice.dao.UserRepository;
import bt.edu.gcit.repositoryservice.dto.CourseRecommendationResponse;
import bt.edu.gcit.repositoryservice.entity.Course;
import bt.edu.gcit.repositoryservice.entity.User;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class RecommendationService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CourseRepository courseRepository;

    public List<CourseRecommendationResponse> getTop10Recommendations(String userId) {
        // 1. Fetch the student profile
        User student = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found"));

        if (student.getRole() != User.Role.student) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "User is not a student");
        }

        // 2. Safely parse student marks
        if (!(student.getAcademicMarks() instanceof Map)) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Invalid academic marks format");
        }
        Map<String, Object> studentMarks = (Map<String, Object>) student.getAcademicMarks();

        // 3. Fetch all courses from the database
        List<Course> allCourses = courseRepository.findAll();

        // 4. Process pipeline: Filter eligible -> Score merit -> Sort descending ->
        // Limit 10
        return allCourses.stream()
                .filter(course -> isEligible(studentMarks, course))
                .map(course -> {
                    double score = calculateMeritScore(studentMarks, course);
                    double roundedScore = Math.round(score * 100.0) / 100.0; // Round to 2 decimal places
                    return new CourseRecommendationResponse(course, roundedScore);
                })
                .sorted(Comparator.comparingDouble(CourseRecommendationResponse::getMeritScore).reversed())
                .limit(10)
                .collect(Collectors.toList());
    }

    private boolean isEligible(Map<String, Object> studentMarks, Course course) {
        Map<String, Object> criteria = course.getEligibility_criteria();
        if (criteria == null || criteria.isEmpty()) {
            return true;
        }

        // 1. Normalize student marks keys to lowercase and clear spaces for easy
        // matching
        Map<String, Double> normalizedStudentMarks = new HashMap<>();
        for (Map.Entry<String, Object> entry : studentMarks.entrySet()) {
            try {
                String normalizedKey = entry.getKey().toLowerCase().replaceAll("\\s+", "");
                // Handle aliases/shorthand names
                if (normalizedKey.equals("math"))
                    normalizedKey = "mathematics";

                normalizedStudentMarks.put(normalizedKey, Double.parseDouble(entry.getValue().toString()));
            } catch (Exception ignored) {
            }
        }

        // 2. Compute dynamic student aggregate percentage
        double studentAgg = calculateStudentAggregate(studentMarks);

        // 3. Process eligibility criteria rules
        for (Map.Entry<String, Object> entry : criteria.entrySet()) {
            String originalKey = entry.getKey();
            String normalizedCriteriaKey = originalKey.toLowerCase().replaceAll("\\s+", "");
            double requiredMark = Double.parseDouble(entry.getValue().toString());

            // Handle variations of overall aggregate fields
            if (normalizedCriteriaKey.contains("aggregate")) {
                if (studentAgg < requiredMark) {
                    return false; // Failed aggregate check
                }
                continue;
            }

            // Handle structural wildcard keys like "requiredsubjects" if nested
            if (normalizedCriteriaKey.equals("requiredsubjects")) {
                continue;
            }

            // Standardize standard subject key aliases
            if (normalizedCriteriaKey.equals("math"))
                normalizedCriteriaKey = "mathematics";

            // Check if student has the subject
            Double studentMark = normalizedStudentMarks.get(normalizedCriteriaKey);
            if (studentMark == null) {
                return false; // Student misses this prerequisite subject entirely
            }

            if (studentMark < requiredMark) {
                return false; // Student's mark is too low
            }
        }

        return true;
    }

    private double calculateMeritScore(Map<String, Object> studentMarks, Course course) {
        Map<String, Object> weights = course.getMerit_ranking();
        if (weights == null || weights.isEmpty()) {
            return calculateStudentAggregate(studentMarks);
        }

        // Normalize student marks for matching
        Map<String, Double> normalizedStudentMarks = new HashMap<>();
        for (Map.Entry<String, Object> entry : studentMarks.entrySet()) {
            try {
                String normKey = entry.getKey().toLowerCase().replaceAll("\\s+", "");
                if (normKey.equals("math"))
                    normKey = "mathematics";
                normalizedStudentMarks.put(normKey, Double.parseDouble(entry.getValue().toString()));
            } catch (Exception ignored) {
            }
        }

        double weightedSum = 0.0;
        double totalWeights = 0.0;
        List<Double> wildcardWeights = new ArrayList<>();
        Set<String> usedSubjects = new HashSet<>();

        for (Map.Entry<String, Object> entry : weights.entrySet()) {
            String key = entry.getKey();
            String normCourseKey = key.toLowerCase().replaceAll("\\s+", "");
            if (normCourseKey.equals("math"))
                normCourseKey = "mathematics";

            double weight = Double.parseDouble(entry.getValue().toString());

            if (normCourseKey.contains("bestsubject")) {
                wildcardWeights.add(weight);
            } else if (normalizedStudentMarks.containsKey(normCourseKey)) {
                double mark = normalizedStudentMarks.get(normCourseKey);
                weightedSum += (mark * weight);
                totalWeights += weight;
                usedSubjects.add(normCourseKey);
            }
        }

        // Process "Best Subject" wildcards from the unused subjects pool
        if (!wildcardWeights.isEmpty()) {
            List<Double> remainingMarks = normalizedStudentMarks.entrySet().stream()
                    .filter(e -> !usedSubjects.contains(e.getKey()) && !e.getKey().equals("stream"))
                    .map(Map.Entry::getValue)
                    .sorted(Comparator.reverseOrder())
                    .collect(Collectors.toList());

            wildcardWeights.sort(Comparator.reverseOrder());

            for (int i = 0; i < wildcardWeights.size(); i++) {
                if (i < remainingMarks.size()) {
                    weightedSum += (remainingMarks.get(i) * wildcardWeights.get(i));
                    totalWeights += wildcardWeights.get(i);
                }
            }
        }

        return totalWeights > 0 ? (weightedSum / totalWeights) : 0.0;
    }

    private double calculateStudentAggregate(Map<String, Object> marksMap) {
        double total = 0;
        int count = 0;
        for (Object val : marksMap.values()) {
            try {
                total += Double.parseDouble(val.toString());
                count++;
            } catch (Exception ignored) {
            }
        }
        return count > 0 ? total / count : 0.0;
    }

}