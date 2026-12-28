package com.clbms.entity;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.*;
@Entity(name="NumberSequence") @Table(name="business_numbersequence")
public class NumberSequence extends Base {
  @Column(name="`key`", unique=true) public String seqKey;
  public int last;
}
