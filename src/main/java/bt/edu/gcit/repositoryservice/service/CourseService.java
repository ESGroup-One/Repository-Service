package bt.edu.gcit.repositoryservice.service;

import bt.edu.gcit.repositoryservice.dao.CourseRepository;
import bt.edu.gcit.repositoryservice.entity.Application;
import bt.edu.gcit.repositoryservice.entity.Course;
import bt.edu.gcit.repositoryservice.entity.User;
import bt.edu.gcit.repositoryservice.util.JwtUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class CourseService {

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private MongoTemplate mongoTemplate;

    public Course addCourse(String token, Course course) {
        if (token.startsWith("Bearer ")) {
            token = token.substring(7);
        }

        String identifier = jwtUtil.extractIdentifier(token);

        Query query = new Query();
        query.addCriteria(new Criteria().orOperator(
                Criteria.where("indexNumber").is(identifier),
                Criteria.where("email").is(identifier)));

        Map<String, Object> adminUser = mongoTemplate.findOne(query, Map.class, "users");

        if (adminUser != null) {
            Course.CollegeInfo collegeInfo = new Course.CollegeInfo();
            // Use .get("_id").toString() if it's an ObjectId, or just .get("_id")
            collegeInfo.setId(adminUser.get("_id").toString());
            collegeInfo.setCollegeName((String) adminUser.get("collegeName"));
            collegeInfo.setWebsiteUrl((String) adminUser.get("websiteUrl"));
            collegeInfo.setContactInfo((String) adminUser.get("contactInfo"));
            collegeInfo.setFullName((String) adminUser.get("fullName"));
            collegeInfo.setEmail((String) adminUser.get("email"));
            collegeInfo.setProfileImageUrl((String) adminUser.get("profileImageUrl"));

            course.setCollege(collegeInfo);
        }

        return courseRepository.save(course);
    }

    public List<Course> getAllCourses() {
        return courseRepository.findAll();
    }

    public List<Course> getCoursesByAdmin(String token) {
        // 1. Clean the token
        if (token.startsWith("Bearer ")) {
            token = token.substring(7);
        }

        String identifier = jwtUtil.extractIdentifier(token);

        Query query = new Query(new Criteria().orOperator(
                Criteria.where("indexNumber").is(identifier),
                Criteria.where("email").is(identifier)));

        Map<String, Object> adminUser = mongoTemplate.findOne(query, Map.class, "users");

        if (adminUser != null) {
            String adminId = adminUser.get("_id").toString();
            // 4. Query the courses collection where college.id matches this admin
            return courseRepository.findByCollegeId(adminId);
        }

        return Collections.emptyList();
    }

    public Course getCourseById(String id) {
        return courseRepository.findById(id)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.NOT_FOUND, "Course not found"));
    }

    public Map<String, Long> getAdminDashboardCounts(String token) {
        if (token != null && token.startsWith("Bearer ")) {
            token = token.substring(7);
        }

        String identifier = jwtUtil.extractIdentifier(token);

        Query query = new Query(new Criteria().orOperator(
                Criteria.where("indexNumber").is(identifier),
                Criteria.where("email").is(identifier)));

        // FIXED: Use concrete User model entity mapping instead of generic Map.class
        User adminUser = mongoTemplate.findOne(query, User.class, "users");

        Map<String, Long> counts = new HashMap<>();
        counts.put("totalCourses", 0L);
        counts.put("totalApplications", 0L);
        counts.put("activeApplications", 0L);

        // Safeguard against missing profile queries or token mapping timeouts
        if (adminUser != null && adminUser.getId() != null) {
            String adminIdStr = adminUser.getId().toString();

            long totalCourses = courseRepository.countByCollegeId(adminIdStr);
            counts.put("totalCourses", totalCourses);

            Query coursesQuery = new Query(new Criteria().orOperator(
                    Criteria.where("college.id").is(adminIdStr),
                    Criteria.where("college.id").is(new org.bson.types.ObjectId(adminIdStr))));
            List<Course> adminCoursesList = mongoTemplate.find(coursesQuery, Course.class, "courses");

            List<String> courseIds = new ArrayList<>();
            for (Course c : adminCoursesList) {
                if (c.getId() != null) {
                    courseIds.add(c.getId());
                }
            }

            if (!courseIds.isEmpty()) {
                Criteria applicationMatchCriteria = Criteria.where("course.id").in(courseIds);

                Query totalAppsQuery = new Query(applicationMatchCriteria);
                long totalApplications = mongoTemplate.count(totalAppsQuery, Application.class, "applications");
                counts.put("totalApplications", totalApplications);

                Query activeAppsQuery = new Query(new Criteria().andOperator(
                        applicationMatchCriteria,
                        Criteria.where("isPlaced").is(false)));
                long activeApplications = mongoTemplate.count(activeAppsQuery, Application.class, "applications");
                counts.put("activeApplications", activeApplications);
            }
        }

        return counts;
    }
}