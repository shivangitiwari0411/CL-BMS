package com.clbms.service;
import com.clbms.entity.*;
import com.clbms.repository.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.fasterxml.jackson.databind.ObjectMapper;
@Service
public class PermissionService {
  private final UserRepository users; private final UserProfileRepository profiles;
  PermissionService(UserRepository users, UserProfileRepository profiles) { this.users = users; this.profiles = profiles; }
  public boolean can(String username, String module, String action) {
    User u = users.findByUsername(username).orElseThrow();
    if (u.isSuperuser) return true;
    var role = profiles.findByUser(u).map(p -> p.role).orElse(null);
    if (role == null) return false;
    try {
      for (var a : new ObjectMapper().readTree(role.permissions).path(module))
        if (a.asText().equals(action)) return true;
      return false;
    } catch (java.io.IOException e) { throw new IllegalStateException(e); }
  }
  public User require(String username, String module, String action) {
    if (!can(username, module, action)) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    return users.findByUsername(username).orElseThrow();
  }
}
