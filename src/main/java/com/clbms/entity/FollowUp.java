package com.clbms.entity;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.*;
@Entity(name="FollowUp") @Table(name="business_followup")
public class FollowUp extends Base {
  @ManyToOne(optional=false) public Company company;
  @ManyToOne public Contact contact;
  @ManyToOne public User assignedTo;
  public Instant dueAt, createdAt = Instant.now();
  public String channel = "Call", channelOther = "", status = "Pending";
  @Column(columnDefinition="text") public String notes = "", outcome = "";
}
