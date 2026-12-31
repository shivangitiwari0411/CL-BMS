package com.clbms.config;

import com.clbms.entity.Role;
import com.clbms.repository.RoleRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.LinkedHashMap;
import java.util.Map;

import com.fasterxml.jackson.databind.ObjectMapper;

@Configuration
public class RoleSeeder {

    @Bean
    CommandLineRunner seedRoles(RoleRepository roles) {
        return args -> {

            ObjectMapper mapper = new ObjectMapper();

            if (roles.findByName("Administrator").isEmpty()) {
                Role admin = new Role();
                admin.name = "Administrator";
                admin.description = "Full access to all modules.";
                admin.permissions = "{}";
                admin.isSystem = true;
                roles.save(admin);
            }

            if (roles.findByName("Manager").isEmpty()) {
                Role manager = new Role();
                manager.name = "Manager";
                manager.description = "Manage business operations and reports.";

                Map<String, Object> permissions = new LinkedHashMap<>();

                permissions.put("dashboard", new String[]{"view"});
                permissions.put("company", new String[]{"view", "add", "edit"});
                permissions.put("contact", new String[]{"view", "add", "edit"});
                permissions.put("followup", new String[]{"view", "add", "edit"});
                permissions.put("training", new String[]{"view", "add", "edit"});
                permissions.put("quotation", new String[]{"view", "add", "edit"});
                permissions.put("invoice", new String[]{"view", "add", "edit", "export"});
                permissions.put("payment", new String[]{"view", "add", "edit"});
                permissions.put("reports", new String[]{"view", "export"});

                manager.permissions = mapper.writeValueAsString(permissions);
                manager.isSystem = true;
                roles.save(manager);
            }

            if (roles.findByName("Employee").isEmpty()) {
                Role employee = new Role();
                employee.name = "Employee";
                employee.description = "Standard employee access.";

                Map<String, Object> permissions = new LinkedHashMap<>();

                permissions.put("dashboard", new String[]{"view"});
                permissions.put("company", new String[]{"view"});
                permissions.put("contact", new String[]{"view"});
                permissions.put("followup", new String[]{"view", "add"});
                permissions.put("training", new String[]{"view"});

                employee.permissions = mapper.writeValueAsString(permissions);
                employee.isSystem = true;
                roles.save(employee);
            }
        };
    }
}