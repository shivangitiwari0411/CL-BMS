package com.clbms.entity;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.*;
@Entity(name="Contact") @Table(name="business_contact")
public class Contact extends Base {
  @ManyToOne(optional=false) public Company company;
  public String name, designation = "", phone = "", email = "";
  public boolean isPrimary;
  public Instant createdAt = Instant.now();
}
