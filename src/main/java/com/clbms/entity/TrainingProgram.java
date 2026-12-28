package com.clbms.entity;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.*;
@Entity(name="TrainingProgram") @Table(name="business_trainingprogram")
public class TrainingProgram extends Base {
  @ManyToOne(optional=false) public Company company;
  public String title, trainingType = "Soft Skills", trainingTypeOther = "", location = "", trainer = "", status = "Planned";
  public LocalDate startDate, endDate;
  public int participants;
  public BigDecimal fee = BigDecimal.ZERO, expense = BigDecimal.ZERO;
  @Column(columnDefinition="text") public String feedback = "";
  public Instant createdAt = Instant.now();
}
