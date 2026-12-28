package com.clbms.repository;
import org.springframework.data.jpa.repository.*;
import com.clbms.entity.*;
import java.util.*;
public interface UserProfileRepository extends JpaRepository<UserProfile, Long> {
  Optional<UserProfile> findByUser(User user);
}
