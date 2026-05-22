package com.cts;

import com.cts.entity.Role;
import com.cts.entity.User;
import com.cts.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class DataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final BCryptPasswordEncoder encoder;

    public DataSeeder(UserRepository userRepository, BCryptPasswordEncoder encoder) {
        this.userRepository = userRepository;
        this.encoder = encoder;
    }

    @Override
    public void run(String... args) {
        if (userRepository.findByEmail("admin@carbooking.com").isEmpty()) {
            User admin = new User();
            admin.setName("Super Admin");
            admin.setEmail("admin@carbooking.com");
            admin.setPassword(encoder.encode("Admin@123"));
            admin.setPhone("9999999999");
            admin.setRole(Role.ADMIN);
            userRepository.save(admin);
        }

        System.out.println("========================================");
        System.out.println("   ADMIN CREDENTIALS                    ");
        System.out.println("========================================");
        System.out.println("   Email   : admin@carbooking.com       ");
        System.out.println("   Password: Admin@123                  ");
        System.out.println("   Role    : ADMIN                      ");
        System.out.println("========================================");
    }
}