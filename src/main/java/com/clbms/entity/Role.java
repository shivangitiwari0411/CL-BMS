package com.clbms.entity;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.*;
@Entity(name="Role") @Table(name="business_role")
public class Role extends Base {
  @Column(unique=true) public String name;
  public String description = "";
  @Column(columnDefinition="text") public String permissions = "{}";
  public boolean isSystem;
  public Instant createdAt = Instant.now();
}
