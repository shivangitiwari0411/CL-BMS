package com.clbms.entity;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.*;
@Entity(name="AuditLog") @Table(name="business_auditlog")
public class AuditLog extends Base {
  @ManyToOne public User user;
  public String action, modelName = "", objectId = "";
  @Column(columnDefinition="text") public String details = "";
  public Instant createdAt = Instant.now();
}
