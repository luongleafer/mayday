package mayday;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class MaydayApplication {

	public static void main(String[] args) {
		SpringApplication.run(MaydayApplication.class, args);
	}

}
