
package com.clbms.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.*;

@Entity(name = "Invoice")
@Table(name = "business_invoice")
public class Invoice extends Base {

  @ManyToOne(optional = false)
  public Company company;

  @ManyToOne
  public Quotation quotation;

  @Column(unique = true)
  public String number;

  public String description, status = "Issued", recipientEmail = "";

  public LocalDate issueDate = LocalDate.now(), dueDate;

  public BigDecimal amount, tdsAmount = BigDecimal.ZERO;

  public Instant createdAt = Instant.now();

  // Username of the person who created this invoice
  @Column(length = 150)
  public String createdByUsername = "";
}

