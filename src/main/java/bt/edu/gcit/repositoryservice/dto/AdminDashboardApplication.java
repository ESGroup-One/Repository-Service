package bt.edu.gcit.repositoryservice.dto;

import lombok.Data;
import java.util.List;
import java.util.Map;

@Data
public class AdminDashboardApplication {
    private Map<String, Long> counts;
    private List<Map<String, Object>> topColleges; 
    private List<DashboardCourseDto> latestCourses;
    private List<DashboardCollegeDto> recentColleges;
    private List<DashboardDailyStatDto> dailyStats;
    private DashboardApplicationStatsDto performanceStats;
}