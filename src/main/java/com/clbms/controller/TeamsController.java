
package com.clbms.controller;

import com.clbms.entity.User;
import com.clbms.entity.UserProfile;
import com.clbms.entity.Role;
import com.clbms.repository.UserRepository;
import com.clbms.repository.UserProfileRepository;
import com.clbms.repository.RoleRepository;

import com.clbms.service.EmployeePerformanceService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.transaction.annotation.Transactional;

import java.security.Principal;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.time.LocalDate;

@Controller
public class TeamsController {

    private final UserRepository users;
    private final UserProfileRepository profiles;
    private final RoleRepository roles;
    private final PasswordEncoder passwordEncoder;
    private final EmployeePerformanceService performanceService;

    public TeamsController(
            UserRepository users,
            UserProfileRepository profiles,
            RoleRepository roles,
            PasswordEncoder passwordEncoder,
            EmployeePerformanceService performanceService) {

        this.users = users;
        this.profiles = profiles;
        this.roles = roles;
        this.passwordEncoder = passwordEncoder;
        this.performanceService = performanceService;
    }

    private boolean isAdmin(Principal principal) {
        if (principal == null) return false;

        return users.findByUsername(principal.getName())
                .map(user -> user.isSuperuser)
                .orElse(false);
    }

    @GetMapping("/teams")
    public String teams(Principal principal, Model model) {

        if (!isAdmin(principal)) return "redirect:/";

        List<User> teamMembers = users.findAll();

        Map<Long, String> roleNames = new LinkedHashMap<>();
        Map<Long, Long> roleIds = new LinkedHashMap<>();

        for (User member : teamMembers) {
            profiles.findByUser(member).ifPresentOrElse(profile -> {
                if (profile.role != null) {
                    roleNames.put(member.id, profile.role.name);
                    roleIds.put(member.id, profile.role.id);
                } else {
                    roleNames.put(member.id, "Not assigned");
                }
            }, () -> {
                String fallback = member.isSuperuser
                        ? "Administrator"
                        : member.isStaff ? "Staff" : "Not assigned";
                roleNames.put(member.id, fallback);
            });
        }

        model.addAttribute("teamMembers", teamMembers);
        model.addAttribute("roles", roles.findAll());
        model.addAttribute("roleNames", roleNames);
        model.addAttribute("roleIds", roleIds);

        model.addAttribute("totalMembers", teamMembers.size());

        long activeMembers = teamMembers.stream()
                .filter(user -> user.isActive)
                .count();

        model.addAttribute("activeMembers", activeMembers);
        model.addAttribute("inactiveMembers",
                teamMembers.size() - activeMembers);

        return "teams";
    }

    @PostMapping("/teams/add")
    @Transactional
    public String addTeamMember(
            Principal principal,
            @RequestParam String firstName,
            @RequestParam String lastName,
            @RequestParam String username,
            @RequestParam String email,
            @RequestParam String password,
            @RequestParam String confirmPassword,
            @RequestParam Long roleId,
            RedirectAttributes redirectAttributes) {

        if (!isAdmin(principal)) return "redirect:/";

        firstName = firstName.trim();
        lastName = lastName.trim();
        username = username.trim();
        email = email.trim();

        if (firstName.isBlank() || username.isBlank()
                || email.isBlank() || password.isBlank()) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", "Please fill in all required fields.");
            return "redirect:/teams";
        }

        if (!username.matches("[a-zA-Z0-9._-]{3,30}")) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", "Invalid username format.");
            return "redirect:/teams";
        }

        if (!email.matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", "Please enter a valid email address.");
            return "redirect:/teams";
        }

        if (users.findByUsername(username).isPresent()) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", "This username is already taken.");
            return "redirect:/teams";
        }

        if (users.findByEmail(email).isPresent()) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", "This email is already registered.");
            return "redirect:/teams";
        }

        if (password.length() < 8) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", "Password must contain at least 8 characters.");
            return "redirect:/teams";
        }

        if (!password.equals(confirmPassword)) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", "Passwords do not match.");
            return "redirect:/teams";
        }

        Role selectedRole = roles.findById(roleId).orElse(null);

        if (selectedRole == null
                || "Administrator".equalsIgnoreCase(selectedRole.name)) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", "Please select a valid employee role.");
            return "redirect:/teams";
        }

        User user = new User();
        user.firstName = firstName;
        user.lastName = lastName;
        user.username = username;
        user.email = email;
        user.password = passwordEncoder.encode(password);
        user.isActive = true;
        user.emailVerified = false;
        user.isSuperuser = false;
        user.isStaff = false;
        user.dateJoined = Instant.now();

        users.save(user);

        UserProfile profile = new UserProfile();
        profile.user = user;
        profile.role = selectedRole;
        profile.createdBy = users.findByUsername(principal.getName())
                .orElse(null);
        profile.createdAt = Instant.now();

        profiles.save(profile);

        redirectAttributes.addFlashAttribute(
                "successMessage",
                "Employee " + username + " has been added successfully.");

        return "redirect:/teams";
    }

    @PostMapping("/teams/edit/{id}")
    @Transactional
    public String editTeamMember(
            Principal principal,
            @PathVariable Long id,
            @RequestParam String firstName,
            @RequestParam String lastName,
            @RequestParam String email,
            @RequestParam Long roleId,
            RedirectAttributes redirectAttributes) {

        if (!isAdmin(principal)) return "redirect:/";

        User user = users.findById(id).orElse(null);

        if (user == null || user.isSuperuser) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", "Employee could not be edited.");
            return "redirect:/teams";
        }

        firstName = firstName.trim();
        lastName = lastName.trim();
        email = email.trim();

        if (firstName.isBlank() || email.isBlank()
                || !email.matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", "Please enter a valid name and email.");
            return "redirect:/teams";
        }

        if (users.findByEmail(email)
                .filter(existing -> !existing.id.equals(id))
                .isPresent()) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", "This email is already used by another employee.");
            return "redirect:/teams";
        }

        Role selectedRole = roles.findById(roleId).orElse(null);

        if (selectedRole == null
                || "Administrator".equalsIgnoreCase(selectedRole.name)) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", "Please select a valid employee role.");
            return "redirect:/teams";
        }

        user.firstName = firstName;
        user.lastName = lastName;
        user.email = email;
        users.save(user);

        UserProfile profile = profiles.findByUser(user)
                .orElseGet(UserProfile::new);

        profile.user = user;
        profile.role = selectedRole;

        if (profile.createdAt == null) {
            profile.createdAt = Instant.now();
        }

        if (profile.createdBy == null) {
            profile.createdBy = users.findByUsername(principal.getName())
                    .orElse(null);
        }

        profiles.save(profile);

        redirectAttributes.addFlashAttribute(
                "successMessage", "Employee details updated successfully.");

        return "redirect:/teams";
    }

    @PostMapping("/teams/deactivate/{id}")
    @Transactional
    public String deactivateEmployee(
            Principal principal,
            @PathVariable Long id,
            RedirectAttributes redirectAttributes) {

        if (!isAdmin(principal)) return "redirect:/";

        User user = users.findById(id).orElse(null);

        if (user == null) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", "Employee not found.");
        } else if (user.isSuperuser
                || user.username.equals(principal.getName())) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", "You cannot deactivate this administrator account.");
        } else {
            user.isActive = false;
            users.save(user);

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    user.username + " has been deactivated.");
        }

        return "redirect:/teams";
    }

    @PostMapping("/teams/reactivate/{id}")
    @Transactional
    public String reactivateEmployee(
            Principal principal,
            @PathVariable Long id,
            RedirectAttributes redirectAttributes) {

        if (!isAdmin(principal)) return "redirect:/";

        User user = users.findById(id).orElse(null);

        if (user == null) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", "Employee not found.");
        } else if (user.isSuperuser) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", "This administrator account cannot be changed here.");
        } else {
            user.isActive = true;
            users.save(user);

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    user.username + " has been reactivated.");
        }

        return "redirect:/teams";
    }
    @GetMapping("/teams/employee/{id}")
    public String employeePerformance(
            Principal principal,
            @PathVariable Long id,
            @RequestParam(defaultValue = "year") String period,
            @RequestParam(required = false) LocalDate date,
            Model model) {

        if (!isAdmin(principal)) {
            return "redirect:/";
        }

        User employee = users.findById(id).orElse(null);

        if (employee == null) {
            return "redirect:/teams";
        }

        if (date == null) {
            date = LocalDate.now(ZoneId.of("Asia/Kolkata"));
        }

        EmployeePerformanceService.PerformanceData performance =
                performanceService.getPerformance(id, period, date);

        model.addAttribute("performance", performance);
        model.addAttribute("employee", employee);
        model.addAttribute("selectedPeriod", period);
        model.addAttribute("selectedDate", date);
        model.addAttribute("pageTitle", "Employee Performance");

        return "employee-performance";
    }
}




