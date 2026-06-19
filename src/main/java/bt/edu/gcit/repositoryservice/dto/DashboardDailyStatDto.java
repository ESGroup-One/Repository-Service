package bt.edu.gcit.repositoryservice.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DashboardDailyStatDto {
    private String day;
    private long views;
    private long applied;
}
