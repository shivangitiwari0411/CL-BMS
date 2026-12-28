
package com.clbms.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String senderEmail;

    public EmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    public void sendOtp(String recipientEmail, String otp) {

        SimpleMailMessage message = new SimpleMailMessage();

        message.setFrom(senderEmail);
        message.setTo(recipientEmail);
        message.setSubject("CL-BMS Password Reset OTP");

        message.setText(
                "Hello,\n\n" +
                        "You requested to reset your CL-BMS account password.\n\n" +
                        "Your verification OTP is: " + otp + "\n\n" +
                        "This OTP is valid for 5 minutes and can only be used once.\n\n" +
                        "If you did not request this, please ignore this email.\n\n" +
                        "Regards,\n" +
                        "CL-BMS Team"
        );

        mailSender.send(message);
    }
}
