package bt.edu.gcit.repositoryservice.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DashboardApplicationStatsDto {
    private long total;
    private long totalApplications;
    private long totalViews;
}
