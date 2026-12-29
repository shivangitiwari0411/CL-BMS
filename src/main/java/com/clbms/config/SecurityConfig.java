package com.clbms.config;

import com.clbms.repository.UserRepository;
import org.springframework.context.annotation.*;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import com.clbms.service.LoginHistoryService;

@Configuration
public class SecurityConfig {
  @Bean
  PasswordEncoder encoder() {
    return new DjangoPasswordEncoder();
  }

  @Bean
  UserDetailsService userDetails(UserRepository users) {
    return name -> users.findByUsername(name)
            .map(u -> User.withUsername(u.username).password(u.password).disabled(!u.isActive).authorities("USER").build())
            .orElseThrow(() -> new UsernameNotFoundException(name));
  }

  @Bean
  @Order(1)
  SecurityFilterChain api(HttpSecurity http) throws Exception {
    return http.securityMatcher("/api/**").authorizeHttpRequests(a -> a.anyRequest().authenticated())
            .httpBasic(Customizer.withDefaults()).csrf(c -> c.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS)).build();
  }


  @Bean
  @Order(2)
  SecurityFilterChain web(
          HttpSecurity http,
          LoginHistoryService loginHistoryService) throws Exception {

    return http
            .authorizeHttpRequests(a -> a
                    .requestMatchers("/css/**", "/error").permitAll()
                    .anyRequest().authenticated()
            )
            .formLogin(f -> f
                    .loginPage("/login")
                    .defaultSuccessUrl("/", true)
                    .successHandler((request, response, authentication) -> {
                      loginHistoryService.recordSuccessfulLogin(
                              request, authentication
                      );
                      response.sendRedirect("/");
                    })
                    .failureHandler((request, response, exception) -> {
                      String username = request.getParameter("username");

                      loginHistoryService.recordFailedLogin(
                              request, username
                      );

                      response.sendRedirect("/login?error");
                    })
                    .permitAll()
            )
            .logout(l -> l
                    .invalidateHttpSession(false)
                    .addLogoutHandler(loginHistoryService)
                    .logoutSuccessUrl("/login?logout")
            )
            .build();
  }

}