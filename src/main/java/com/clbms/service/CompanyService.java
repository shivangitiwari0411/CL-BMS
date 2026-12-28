
package com.clbms.service;

import com.clbms.entity.*;
import com.clbms.repository.*;

import java.util.*;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class CompanyService {

  private final CompanyRepository companies;
  private final ContactRepository contacts;
  private final FollowUpRepository followUps;

  CompanyService(CompanyRepository c, ContactRepository ct, FollowUpRepository f) {
    companies = c;
    contacts = ct;
    followUps = f;
  }

  public List<Company> search(String q, String city, String sector, String status) {
    return companies.searchClients(
            clean(q),
            clean(city),
            clean(sector),
            clean(status)
    );
  }

  private String clean(String value) {
    return value == null ? "" : value.strip();
  }

  public long count() {
    return companies.count();
  }

  public Company get(Long id) {
    return companies.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
  }

  public void save(Long id, String name, String sector, String city,
                   String website, String status, String address, String notes) {

    if (name == null || name.isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Name is required");
    }

    Company c = id == null ? new Company() : get(id);

    c.name = name.strip();
    c.sector = sector;
    c.city = city;
    c.website = website;
    c.status = status;
    c.address = address;
    c.notes = notes;

    companies.save(c);
  }

  public void delete(Long id) {
    Company c = get(id);

    followUps.deleteByCompany(c);
    contacts.deleteByCompany(c);
    companies.delete(c);
  }
}
