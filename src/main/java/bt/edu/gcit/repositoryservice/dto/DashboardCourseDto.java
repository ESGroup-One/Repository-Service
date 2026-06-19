package bt.edu.gcit.repositoryservice.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DashboardCourseDto {
    private String id;
    private String college;
    private String title;
    private String description;
    private String logoUrl;
    private Integer govSeats;
    private Integer selfFinancedSeats;
    private LocalDateTime createdAt;
}
