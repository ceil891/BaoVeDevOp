package com.minimart.customer;

import com.minimart.customer.repository.CustomerRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.security.crypto.password.PasswordEncoder;

@SpringBootApplication
public class CustomerServiceApplication {
    private static final String PLACEHOLDER_HASH = "$2a$10$7JB720yubVSZvUI0rEqK/.VqGOZTH.ulu33dHOiBE8ByOhJIrdAu2";

    public static void main(String[] args) {
        SpringApplication.run(CustomerServiceApplication.class, args);
    }

    @Bean
    CommandLineRunner syncSeedPasswords(CustomerRepository customerRepository, PasswordEncoder passwordEncoder) {
        return args -> {
            String validHash = passwordEncoder.encode("123456");
            customerRepository.findAll().stream()
                    .filter(c -> PLACEHOLDER_HASH.equals(c.getPassword()))
                    .forEach(c -> {
                        c.setPassword(validHash);
                        customerRepository.save(c);
                    });
        };
    }
}
