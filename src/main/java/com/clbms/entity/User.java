package com.clbms.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.*;

@Entity(name = "User")
@Table(name = "auth_user")
public class User extends Base {
    @Column(unique = true, nullable = false)
    public String username;
    public String password, firstName = "", lastName = "", email = "";
  public boolean emailVerified = false;
    public boolean isSuperuser, isStaff, isActive = true;
    public Instant dateJoined = Instant.now(), lastLogin;

}
