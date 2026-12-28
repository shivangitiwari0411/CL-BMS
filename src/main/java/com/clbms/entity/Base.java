package com.clbms.entity;
import jakarta.persistence.*;
@MappedSuperclass public class Base {
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
}
