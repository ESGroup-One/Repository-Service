package bt.edu.gcit.repositoryservice.service;

import bt.edu.gcit.repositoryservice.entity.Application;
import bt.edu.gcit.repositoryservice.entity.Course;
import bt.edu.gcit.repositoryservice.entity.User;
import bt.edu.gcit.repositoryservice.util.JwtUtil;

import org.bson.types.ObjectId;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class DashboardAnalyticsService {

    @Autowired
    private MongoTemplate mongoTemplate;

    @Autowired
    private JwtUtil jwtUtil;

    public Map<String, Object> getSuperAdminAnalytics() {
        Map<String, Object> response = new HashMap<>();

        long totalApplications = mongoTemplate.count(new Query(), Application.class, "applications");

        Query placedQuery = new Query(Criteria.where("isPlaced").is(true));
        long totalPlaced = mongoTemplate.count(placedQuery, Application.class, "applications");

        Query activeCoursesQuery = new Query();
        long activeCourses = mongoTemplate.count(activeCoursesQuery, Course.class, "courses");

        Query grantQuery = new Query(Criteria.where("applicationType").is("higher-education"));
        long totalGrants = mongoTemplate.count(grantQuery, Application.class, "applications");

        Query selfFinanceQuery = new Query(Criteria.where("applicationType").is("self-financed"));
        long totalSelfFinance = mongoTemplate.count(selfFinanceQuery, Application.class, "applications");

        Map<String, Object> summary = new HashMap<>();
        summary.put("totalApplications", totalApplications);
        summary.put("totalPlaced", totalPlaced);
        summary.put("activeCourses", activeCourses);
        summary.put("higherEducationGrants", totalGrants);
        summary.put("selfFinancedApplications", totalSelfFinance);
        response.put("summary", summary);

        LocalDateTime startOfRange = LocalDate.now().minusDays(6).atStartOfDay();
        Query recentAppsQuery = new Query(Criteria.where("submittedAt").gte(startOfRange));
        List<Application> recentApplications = mongoTemplate.find(recentAppsQuery, Application.class, "applications");

        response.put("weeklyChart", buildRollingChartData(recentApplications));

        return response;
    }

    public Map<String, Object> getAdminAnalytics(String token) {
        // 1. Defensively strip out the Bearer authentication prefix string
        if (token != null && token.startsWith("Bearer ")) {
            token = token.substring(7);
        }

        // 2. Decode the context identifier
        String identifier = jwtUtil.extractIdentifier(token);

        // 3. Match against your user collection
        Query query = new Query(new Criteria().orOperator(
                Criteria.where("indexNumber").is(identifier),
                Criteria.where("email").is(identifier)));

        User adminUser = mongoTemplate.findOne(query, User.class, "users");

        // Initialize clean fallbacks
        Map<String, Object> response = new HashMap<>();
        Map<String, Object> summary = new HashMap<>(); // Using Object value to handle different numerical types cleanly
        List<Map<String, Object>> weeklyChart = new ArrayList<>();

        summary.put("totalPlaced", 0L);
        summary.put("higherEducationGrants", 0L);
        summary.put("selfFinancedApplications", 0L);
        summary.put("totalApplications", 0L);
        summary.put("activeCourses", 0L);

        response.put("summary", summary);
        response.put("weeklyChart", weeklyChart);

        // 4. Null verification check
        if (adminUser == null || adminUser.getId() == null) {
            return response;
        }

        String adminIdStr = adminUser.getId().toString();

        try {
            // Step A: Retrieve courses managed by this admin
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

            summary.put("activeCourses", (long) courseIds.size());

            if (!courseIds.isEmpty()) {
                Criteria applicationMatchCriteria = Criteria.where("course.id").in(courseIds);

                // Fetch core count metrics
                long totalApps = mongoTemplate.count(new Query(applicationMatchCriteria), Application.class,
                        "applications");
                summary.put("totalApplications", totalApps);

                long placedApps = mongoTemplate.count(new Query(new Criteria().andOperator(
                        applicationMatchCriteria,
                        Criteria.where("status").is("placed"))), Application.class, "applications");
                summary.put("totalPlaced", placedApps);

                long grantApps = mongoTemplate.count(new Query(new Criteria().andOperator(
                        applicationMatchCriteria,
                        Criteria.where("applicationType").is("higher-education"))), Application.class, "applications");
                summary.put("higherEducationGrants", grantApps);

                long selfFinanceApps = mongoTemplate.count(new Query(new Criteria().andOperator(
                        applicationMatchCriteria,
                        Criteria.where("applicationType").is("self-financed"))), Application.class, "applications");
                summary.put("selfFinancedApplications", selfFinanceApps);

                LocalDateTime startOfRange = LocalDate.now().minusDays(6).atStartOfDay();
                Query adminRecentAppsQuery = new Query(new Criteria().andOperator(
                        applicationMatchCriteria,
                        Criteria.where("submittedAt").gte(startOfRange)));

                List<Application> adminRecentApplications = mongoTemplate.find(adminRecentAppsQuery, Application.class,
                        "applications");

                response.put("weeklyChart", buildRollingChartData(adminRecentApplications));
            } else {
                response.put("weeklyChart", buildRollingChartData(new ArrayList<>()));
            }
        } catch (Exception e) {
            System.err.println("Database trace context extraction error: " + e.getMessage());
            response.put("weeklyChart", buildRollingChartData(new ArrayList<>()));
        }

        return response;
    }

    private List<Map<String, Object>> buildRollingChartData(List<Application> applications) {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        List<String> lastSevenDates = new ArrayList<>();
        Map<String, Integer> grantMap = new HashMap<>();
        Map<String, Integer> selfMap = new HashMap<>();

        for (int i = 6; i >= 0; i--) {
            String dateString = LocalDate.now().minusDays(i).format(formatter);
            lastSevenDates.add(dateString);
            grantMap.put(dateString, 0);
            selfMap.put(dateString, 0);
        }

        for (Application app : applications) {
            if (app.getSubmittedAt() != null) {
                String appDateString = app.getSubmittedAt().toLocalDate().format(formatter);
                if (grantMap.containsKey(appDateString)) {
                    if ("higher-education".equalsIgnoreCase(app.getApplicationType())) {
                        grantMap.put(appDateString, grantMap.get(appDateString) + 1);
                    } else if ("self-financed".equalsIgnoreCase(app.getApplicationType())) {
                        selfMap.put(appDateString, selfMap.get(appDateString) + 1);
                    }
                }
            }
        }

        List<Map<String, Object>> chartData = new ArrayList<>();
        for (String dateStr : lastSevenDates) {
            Map<String, Object> dayData = new LinkedHashMap<>();
            dayData.put("date", dateStr);
            dayData.put("grantCount", grantMap.get(dateStr));
            dayData.put("selfFinanceCount", selfMap.get(dateStr));
            chartData.add(dayData);
        }

        return chartData;
    }

    public List<Application> getRecentAdminApplications(String token) {
        // 1. Strip the Bearer token prefix cleanly
        if (token != null && token.startsWith("Bearer ")) {
            token = token.substring(7);
        }

        // 2. Resolve admin profile identifier
        String identifier = jwtUtil.extractIdentifier(token);
        Query query = new Query(new Criteria().orOperator(
                Criteria.where("indexNumber").is(identifier),
                Criteria.where("email").is(identifier)));
        User adminUser = mongoTemplate.findOne(query, User.class, "users");

        // Fallback safely if user context doesn't exist
        if (adminUser == null || adminUser.getId() == null) {
            return new ArrayList<>();
        }

        String adminIdStr = adminUser.getId().toString();

        try {
            // 3. Find all courses listed under this admin's college scope
            Query coursesQuery = new Query(new Criteria().orOperator(
                    Criteria.where("college.id").is(adminIdStr),
                    Criteria.where("college.id").is(new ObjectId(adminIdStr))));
            List<Course> adminCoursesList = mongoTemplate.find(coursesQuery, Course.class, "courses");

            List<String> courseIds = new ArrayList<>();
            for (Course c : adminCoursesList) {
                if (c.getId() != null) {
                    courseIds.add(c.getId());
                }
            }

            // If this college hasn't created any courses yet, return empty list cleanly
            if (courseIds.isEmpty()) {
                return new ArrayList<>();
            }

            Query recentAppsQuery = new Query(Criteria.where("course.id").in(courseIds));
            recentAppsQuery.with(Sort.by(Sort.Direction.DESC, "submittedAt"));
            recentAppsQuery.limit(10);

            return mongoTemplate.find(recentAppsQuery, Application.class, "applications");

        } catch (Exception e) {
            System.err.println("Error fetching recent applications collection context: " + e.getMessage());
            return new ArrayList<>();
        }
    }
}