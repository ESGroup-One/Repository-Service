package bt.edu.gcit.repositoryservice.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DashboardCollegeDto {
    private String id;
    private String name;
    private String logo;
    private String adminName;
    private String adminEmail;
    private String website;
    private String contactInfo;
}
