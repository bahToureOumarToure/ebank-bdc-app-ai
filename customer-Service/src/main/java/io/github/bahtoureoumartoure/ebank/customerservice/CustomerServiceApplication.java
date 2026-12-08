package io.github.bahtoureoumartoure.ebank.customerservice;

import io.github.bahtoureoumartoure.ebank.customerservice.domain.Customer;
import io.github.bahtoureoumartoure.ebank.customerservice.repository.CustomerRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class CustomerServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(CustomerServiceApplication.class, args);
    }

    @Bean
    CommandLineRunner commandLineRunner(CustomerRepository customerRepository) {
        return args -> {
            customerRepository.save(Customer.builder()
                    .name("John Doe")
                    .email("john.doe@example.com")
                    .build());
            customerRepository.save(Customer.builder()
                    .name("Jane Doe")
                    .email("jane.doe@example.com")
                    .build());
        };

    }


}
