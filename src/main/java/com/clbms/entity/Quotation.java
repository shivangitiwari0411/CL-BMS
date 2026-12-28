package com.clbms.entity;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.*;
@Entity(name="Quotation") @Table(name="business_quotation")
public class Quotation extends Base {
  @ManyToOne(optional=false) public Company company;
  @Column(unique=true) public String reference;
  public String title, status = "Draft";
  public BigDecimal amount;
  public LocalDate validUntil;
  @Column(columnDefinition="text") public String notes = "";
  public Instant createdAt = Instant.now();
}
