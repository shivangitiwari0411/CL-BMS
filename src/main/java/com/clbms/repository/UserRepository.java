
package com.clbms.repository;

import org.springframework.data.jpa.repository.*;
import com.clbms.entity.*;
import java.util.*;

public interface UserRepository extends JpaRepository<User, Long> {

  Optional<User> findByUsername(String username);

  Optional<User> findByEmail(String email);

  boolean existsByEmailAndIdNot(String email, Long id);
}

