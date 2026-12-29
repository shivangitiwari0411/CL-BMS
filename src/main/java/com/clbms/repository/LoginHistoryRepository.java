
package com.clbms.repository;

import com.clbms.entity.LoginHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface LoginHistoryRepository
        extends JpaRepository<LoginHistory, Long> {

    List<LoginHistory> findAllByOrderByLoginAtDesc();

    Optional<LoginHistory>
    findTopBySessionIdAndLogoutAtIsNullOrderByLoginAtDesc(
            String sessionId);
}
