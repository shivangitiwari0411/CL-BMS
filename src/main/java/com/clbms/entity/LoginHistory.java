
package com.clbms.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "business_login_history")
public class LoginHistory extends Base {

    @Column(nullable = false)
    public String username;

    public String ipAddress = "";

    @Column(length = 1000)
    public String userAgent = "";

    @Column(nullable = false)
    public Instant loginAt = Instant.now();

    public Instant logoutAt;

    @Column(unique = true)
    public String sessionId;

    // SUCCESS or FAILED
    @Column(nullable = false)
    public String status = "SUCCESS";

    public LoginHistory() {
    }
}
