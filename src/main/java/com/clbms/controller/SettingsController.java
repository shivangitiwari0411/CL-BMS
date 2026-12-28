
package com.clbms.controller;

import com.clbms.entity.User;
import com.clbms.repository.UserRepository;
import com.clbms.service.PasswordResetOtpService;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.util.StringUtils;
@Controller
public class SettingsController {

    private final UserRepository users;
    private final PasswordResetOtpService otpService;

    public SettingsController(
            UserRepository users,
            PasswordResetOtpService otpService) {

        this.users = users;
        this.otpService = otpService;
    }

    private User currentUser(Principal me) {
        return users.findByUsername(me.getName())
                .orElseThrow(() ->
                        new IllegalStateException("User not found."));
    }

    @GetMapping("/settings")
    public String settings(Principal me, Model model) {

        User user = currentUser(me);

        model.addAttribute("user", user);

        return "settings";
    }

    @PostMapping("/settings/otp/send")
    public String sendOtp(
            Principal me,
            RedirectAttributes ra) {

        try {
            User user = currentUser(me);

            otpService.sendOtp(user);

            ra.addFlashAttribute(
                    "success",
                    "OTP sent to your registered email address.");

        } catch (Exception e) {

            ra.addFlashAttribute(
                    "error",
                    e.getMessage());
        }

        return "redirect:/settings";
    }

    @PostMapping("/settings/otp/verify")
    public String verifyOtp(
            @RequestParam String otp,
            Principal me,
            RedirectAttributes ra) {

        try {
            User user = currentUser(me);

            otpService.verifyOtp(user, otp);

            ra.addFlashAttribute(
                    "success",
                    "Email verified successfully. You can now reset your password.");

            ra.addFlashAttribute("otpVerified", true);

        } catch (Exception e) {

            ra.addFlashAttribute(
                    "error",
                    e.getMessage());
        }

        return "redirect:/settings";
    }

    @PostMapping("/settings/password/reset")
    public String resetPassword(
            @RequestParam String newPassword,
            @RequestParam String confirmPassword,
            Principal me,
            RedirectAttributes ra) {

        if (newPassword == null || newPassword.length() < 8) {

            ra.addFlashAttribute(
                    "error",
                    "Password must contain at least 8 characters.");

            return "redirect:/settings";
        }

        if (!newPassword.equals(confirmPassword)) {

            ra.addFlashAttribute(
                    "error",
                    "Passwords do not match.");

            return "redirect:/settings";
        }

        try {

            User user = currentUser(me);

            otpService.resetPassword(user, newPassword);

            ra.addFlashAttribute(
                    "success",
                    "Password updated successfully.");

        } catch (Exception e) {

            ra.addFlashAttribute(
                    "error",
                    e.getMessage());
        }

        return "redirect:/settings";
    }

    @PostMapping("/settings/email/update")
    public String updateEmail(
            @RequestParam String email,
            Principal me,
            RedirectAttributes ra) {

        try {
            User user = currentUser(me);

            email = email.trim().toLowerCase();

            if (!StringUtils.hasText(email) ||
                    !email.matches("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) {

                throw new IllegalArgumentException(
                        "Please enter a valid email address.");
            }

            if (users.existsByEmailAndIdNot(email, user.id)) {
                throw new IllegalArgumentException(
                        "This email address is already registered.");
            }

            user.email = email;
            user.emailVerified = false;

            users.save(user);

            ra.addFlashAttribute(
                    "success",
                    "Email address saved. Verify it using the OTP before resetting your password.");

        } catch (Exception e) {
            ra.addFlashAttribute("error", e.getMessage());
        }

        return "redirect:/settings";
    }

}
