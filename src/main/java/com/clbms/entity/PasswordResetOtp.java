
package com.clbms.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity(name = "PasswordResetOtp")
@Table(name = "password_reset_otp")
public class PasswordResetOtp extends Base {

    @OneToOne(optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    public User user;

    @Column(nullable = false)
    public String otpHash;

    public Instant createdAt;
    public Instant expiresAt;
    public Instant verifiedAt;
    public Instant requestWindowStartedAt;

    public int attempts = 0;
    public int requestCount = 0;
}

