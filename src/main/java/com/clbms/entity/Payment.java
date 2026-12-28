package com.clbms.entity;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.*;
@Entity(name="Payment") @Table(name="business_payment")
public class Payment extends Base {
  @ManyToOne(optional=false) public Invoice invoice;
  public BigDecimal amount;
  public LocalDate paidOn = LocalDate.now();
  public String method = "Bank Transfer", methodOther = "", reference = "";
  @Column(columnDefinition="text") public String notes = "";
  @ManyToOne @JoinColumn(name="created_by_id") public User createdBy;
}
