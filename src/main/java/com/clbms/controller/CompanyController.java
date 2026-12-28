package com.clbms.controller;

import com.clbms.entity.Company;
import com.clbms.service.*;

import java.security.Principal;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import com.clbms.service.DashboardAnalyticsService;

@Controller
public class CompanyController {
    private final CompanyService companies;
    private final PermissionService perms;
    private final DashboardAnalyticsService analytics;


    CompanyController(CompanyService c, PermissionService p, DashboardAnalyticsService analytics) {
        this.companies = c;
        this.perms = p;
        this.analytics=analytics;
    }

  @GetMapping("/")
  String dashboard(Principal me, Model model) {

    if (perms.can(me.getName(), "company", "view")) {
      model.addAttribute("total", companies.count());
    }

    model.addAllAttributes(analytics.dashboardData());

    return "dashboard";
  }

    @GetMapping("/login")
    String login() {
        return "login";
    }


    @GetMapping("/companies")
    String list(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "") String city,
            @RequestParam(defaultValue = "") String sector,
            @RequestParam(defaultValue = "") String status,
            Principal me,
            Model model
    ) {
        perms.require(me.getName(), "company", "view");

        model.addAttribute("companies", companies.search(q, city, sector, status));

        model.addAttribute("q", q);
        model.addAttribute("city", city);
        model.addAttribute("sector", sector);
        model.addAttribute("status", status);

        return "companies/list";
    }

    @GetMapping({"/companies/new", "/companies/{id}/edit"})
    String form(@PathVariable(required = false) Long id, Principal me, Model model) {
        perms.require(me.getName(), "company", id == null ? "add" : "edit");
        model.addAttribute("c", id == null ? new Company() : companies.get(id));
        return "companies/form";
    }

    @PostMapping("/companies/save")
    String save(@RequestParam(required = false) Long id, @RequestParam String name, @RequestParam String sector,
                @RequestParam String city, @RequestParam String website, @RequestParam String status,
                @RequestParam String address, @RequestParam String notes, Principal me, RedirectAttributes ra) {
        perms.require(me.getName(), "company", id == null ? "add" : "edit");
        companies.save(id, name, sector, city, website, status, address, notes);
        ra.addFlashAttribute("msg", "Company saved.");
        return "redirect:/companies";
    }

    @PostMapping("/companies/{id}/delete")
    String delete(@PathVariable Long id, Principal me, RedirectAttributes ra) {
        perms.require(me.getName(), "company", "delete");
        try {
            companies.delete(id);
            ra.addFlashAttribute("msg", "Company deleted.");
        } catch (DataIntegrityViolationException e) {
            ra.addFlashAttribute("msg", "Cannot delete: this company has trainings, quotations or invoices.");
        }
        return "redirect:/companies";
    }
}
