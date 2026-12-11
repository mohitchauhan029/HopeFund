package NGO.Crowdfunding.config;

import NGO.Crowdfunding.entity.Admin;
import NGO.Crowdfunding.repository.AdminRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

@Configuration
public class AdminConfig {

    @Bean
    public BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public CommandLineRunner createAdmin(
            AdminRepository adminRepository,
            BCryptPasswordEncoder passwordEncoder) {

        return args -> {

            if (adminRepository.findByEmail("admin@hopefund.com").isEmpty()) {

                Admin admin = new Admin();

                admin.setEmail("admin@hopefund.com");
                admin.setPassword(
                        passwordEncoder.encode("HopeFundAdmin@2026")
                );

                adminRepository.save(admin);

                System.out.println("Admin account created successfully!");
            }
        };
    }
}