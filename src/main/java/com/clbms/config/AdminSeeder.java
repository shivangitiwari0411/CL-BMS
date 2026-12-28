package com.clbms.config;
import com.clbms.entity.User;
import com.clbms.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.*;
import org.springframework.security.crypto.password.PasswordEncoder;
@Configuration
public class AdminSeeder {
  @Bean CommandLineRunner seed(UserRepository users, PasswordEncoder encoder) {
    return args -> {
      String pw = System.getenv().getOrDefault("ADMIN_PASSWORD", "Admin@123");
      if (pw.isBlank() || users.findByUsername("admin").isPresent()) return;
      User u = new User();
      u.username = "admin"; u.password = encoder.encode(pw); u.isSuperuser = u.isStaff = true;
      users.save(u);
    };
  }
}
