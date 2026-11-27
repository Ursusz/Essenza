package ro.unibuc.essenza;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class EssenzaApplication {

    public static void main(String[] args) {
        SpringApplication.run(EssenzaApplication.class, args);
    }
}
