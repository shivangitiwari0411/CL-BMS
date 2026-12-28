package com.clbms.entity;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.*;
@Entity(name="UserProfile") @Table(name="business_userprofile")
public class UserProfile extends Base {
  @OneToOne(optional=false) public User user;
  @ManyToOne public Role role;
  @ManyToOne @JoinColumn(name="created_by_id") public User createdBy;
  public String phone = "";
  public Instant createdAt = Instant.now();
}
