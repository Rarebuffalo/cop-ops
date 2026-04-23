package in.copmap.ops;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class CopMapApplication {
    public static void main(String[] args) {
        SpringApplication.run(CopMapApplication.class, args);
    }
}
