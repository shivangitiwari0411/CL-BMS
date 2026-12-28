package com.clbms.entity;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.*;
@Entity(name="Company") @Table(name="business_company")
public class Company extends Base {
  public String name, sector = "Corporate", sectorOther = "", city = "", website = "", status = "new";
  @Column(columnDefinition="text") public String address = "", notes = "";
  @ManyToOne @JoinColumn(name="assigned_to_id") @com.fasterxml.jackson.annotation.JsonIgnore public User assignedTo;
  public Instant createdAt = Instant.now();
}
