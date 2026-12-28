
package com.clbms.repository;

import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import com.clbms.entity.*;
import java.util.*;

public interface CompanyRepository extends JpaRepository<Company, Long> {

  @Query("""
        SELECT c FROM Company c
        WHERE
            (:q = '' OR LOWER(c.name) LIKE LOWER(CONCAT('%', :q, '%')))
        AND (:city = '' OR LOWER(c.city) LIKE LOWER(CONCAT('%', :city, '%')))
        AND (:sector = '' OR LOWER(c.sector) = LOWER(:sector))
        AND (:status = '' OR LOWER(c.status) = LOWER(:status))
        ORDER BY c.name ASC
        """)
  List<Company> searchClients(
          @Param("q") String q,
          @Param("city") String city,
          @Param("sector") String sector,
          @Param("status") String status
  );
}

