
package com.clbms.service;

import com.clbms.entity.PasswordResetOtp;
import com.clbms.entity.User;
import com.clbms.repository.PasswordResetOtpRepository;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.Duration;
import com.clbms.repository.UserRepository;

@Service
public class PasswordResetOtpService {

    private final PasswordResetOtpRepository otpRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;

    private final SecureRandom random = new SecureRandom();

    private static final int OTP_EXPIRY_MINUTES = 5;
    private static final int MAX_ATTEMPTS = 5;
    private static final int MAX_REQUESTS_PER_HOUR = 5;
    private static final int RESEND_COOLDOWN_SECONDS = 60;
    private final UserRepository users;

    public PasswordResetOtpService(
            PasswordResetOtpRepository otpRepository,
            PasswordEncoder passwordEncoder,
            EmailService emailService,
            UserRepository users) {

        this.otpRepository = otpRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
        this.users = users;
    }

    @Transactional
    public void sendOtp(User user) {

        if (user.email == null || user.email.isBlank()) {
            throw new IllegalStateException(
                    "Please add a registered email address first.");
        }

        Instant now = Instant.now();

        PasswordResetOtp record = otpRepository
                .findByUser_Id(user.id)
                .orElseGet(PasswordResetOtp::new);

        // Rate limiting
        if (record.requestWindowStartedAt != null &&
                Duration.between(record.requestWindowStartedAt, now)
                        .toHours() < 1) {

            if (record.requestCount >= MAX_REQUESTS_PER_HOUR) {
                throw new IllegalStateException(
                        "OTP request limit reached. Try again later.");
            }

            if (record.createdAt != null &&
                    Duration.between(record.createdAt, now).getSeconds()
                            < RESEND_COOLDOWN_SECONDS) {

                throw new IllegalStateException(
                        "Please wait 60 seconds before requesting another OTP.");
            }

            record.requestCount++;

        } else {
            record.requestWindowStartedAt = now;
            record.requestCount = 1;
        }

        String otp = String.format("%06d",
                random.nextInt(1_000_000));

        record.user = user;
        record.otpHash = passwordEncoder.encode(otp);
        record.createdAt = now;
        record.expiresAt = now.plus(Duration.ofMinutes(
                OTP_EXPIRY_MINUTES));
        record.verifiedAt = null;
        record.attempts = 0;

        otpRepository.save(record);

        try {
            emailService.sendOtp(user.email, otp);
        } catch (Exception e) {
            record.otpHash = "";
            record.expiresAt = now;
            otpRepository.save(record);

            throw new IllegalStateException(
                    "Unable to send OTP. Please try again later.", e);
        }
    }

    @Transactional(noRollbackFor = IllegalArgumentException.class)
    public boolean verifyOtp(User user, String enteredOtp) {

        PasswordResetOtp record = otpRepository
                .findByUser_Id(user.id)
                .orElseThrow(() ->
                        new IllegalStateException(
                                "Please request an OTP first."));

        Instant now = Instant.now();

        if (record.verifiedAt != null) {
            throw new IllegalStateException(
                    "This OTP has already been verified.");
        }

        if (record.expiresAt == null ||
                now.isAfter(record.expiresAt)) {
            throw new IllegalStateException(
                    "OTP has expired. Please request a new one.");
        }

        if (record.attempts >= MAX_ATTEMPTS) {
            throw new IllegalStateException(
                    "Too many incorrect attempts. Request a new OTP.");
        }

        record.attempts++;

        if (!passwordEncoder.matches(
                enteredOtp, record.otpHash)) {

            otpRepository.save(record);
            throw new IllegalArgumentException(
                    "Incorrect OTP. Please try again.");
        }

        record.verifiedAt = now;

        user.emailVerified = true;

        users.save(user);
        otpRepository.save(record);

        return true;
    }
    @Transactional
    public void resetPassword(User user, String newPassword) {

        PasswordResetOtp record = otpRepository
                .findByUser_Id(user.id)
                .orElseThrow(() ->
                        new IllegalStateException("Please verify your OTP first."));

        Instant now = Instant.now();

        if (record.verifiedAt == null ||
                record.expiresAt == null ||
                now.isAfter(record.expiresAt) ||
                now.isAfter(record.verifiedAt.plus(Duration.ofMinutes(5)))) {

            throw new IllegalStateException(
                    "OTP verification expired. Please verify a new OTP.");
        }

        user.password = passwordEncoder.encode(newPassword);

        users.save(user);

        // Delete OTP after successful password reset.
        otpRepository.delete(record);
    }
}
