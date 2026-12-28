package com.clbms.repository;
import org.springframework.data.jpa.repository.*;
import com.clbms.entity.*;
import java.util.*;
import jakarta.persistence.LockModeType;
public interface InvoiceRepository extends JpaRepository<Invoice, Long> {
  @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select i from Invoice i where i.id = :id")
  Optional<Invoice> lockById(Long id);
}
