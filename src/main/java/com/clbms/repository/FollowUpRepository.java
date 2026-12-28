package com.clbms.repository;
import org.springframework.data.jpa.repository.*;
import com.clbms.entity.*;
import java.util.*;
public interface FollowUpRepository extends JpaRepository<FollowUp, Long> {
  void deleteByCompany(Company company);
}
