// package bt.edu.gcit.repositoryservice;

// import org.springframework.boot.SpringApplication;
// import org.springframework.boot.autoconfigure.SpringBootApplication;

// @SpringBootApplication
// public class RepositoryserviceApplication {

// 	public static void main(String[] args) {
// 		SpringApplication.run(RepositoryserviceApplication.class, args);
// 	}

// }

package bt.edu.gcit.repositoryservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = "bt.edu.gcit.repositoryservice") // <-- FORCE SPRING TO SCAN ALL PACKAGES
public class RepositoryServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(RepositoryServiceApplication.class, args);
    }
}