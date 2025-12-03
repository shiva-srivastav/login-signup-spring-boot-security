package com.twisty.loginsignup;

import com.twisty.loginsignup.model.Role;
import com.twisty.loginsignup.repository.RoleRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class LoginSignupApplication {

    public static void main(String[] args) {
        SpringApplication.run(LoginSignupApplication.class, args);
    }

    @Bean
    CommandLineRunner initRoles(RoleRepository roleRepository) {
        return args -> {
            createRoleIfNotFound(roleRepository, "ROLE_ADMIN");
            createRoleIfNotFound(roleRepository, "ROLE_SELLER");
            createRoleIfNotFound(roleRepository, "ROLE_BUYER");
        };
    }

    private void createRoleIfNotFound(RoleRepository roleRepository, String name) {
        roleRepository.findByName(name).orElseGet(() -> {
            Role role = new Role();
            role.setName(name);
            return roleRepository.save(role);
        });
    }
}
