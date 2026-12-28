package com.clbms.repository;
import org.springframework.data.jpa.repository.*;
import com.clbms.entity.*;
import java.util.*;
public interface ContactRepository extends JpaRepository<Contact, Long> {
  void deleteByCompany(Company company);
}
