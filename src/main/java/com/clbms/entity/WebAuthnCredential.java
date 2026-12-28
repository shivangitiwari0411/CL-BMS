package com.clbms.entity;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.*;
@Entity(name="WebAuthnCredential") @Table(name="business_webauthncredential")
public class WebAuthnCredential extends Base {
  @ManyToOne(optional=false) public User user;
  public String name, transports = "";
  @Column(unique=true, length=512) public String credentialId;
  @Column(length=2048) public byte[] publicKey;
  public long signCount;
  public Instant createdAt = Instant.now(), lastUsedAt;
}
