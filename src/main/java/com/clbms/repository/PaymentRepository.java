package com.clbms.repository;
import org.springframework.data.jpa.repository.*;
import com.clbms.entity.*;
import java.util.*;
import java.math.BigDecimal;
public interface PaymentRepository extends JpaRepository<Payment, Long> {
  @Query("select coalesce(sum(p.amount), 0) from Payment p where p.invoice = :invoice")
  BigDecimal totalPaid(Invoice invoice);
}
