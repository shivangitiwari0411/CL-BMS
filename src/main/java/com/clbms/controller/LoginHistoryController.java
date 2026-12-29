
package com.clbms.controller;

import com.clbms.entity.LoginHistory;
import com.clbms.repository.LoginHistoryRepository;
import com.clbms.repository.UserRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.util.List;
import java.util.stream.Collectors;
import com.clbms.entity.Invoice;
import jakarta.persistence.EntityManager;
import java.util.LinkedHashMap;
import java.util.Map;

@Controller
public class LoginHistoryController {

    private final LoginHistoryRepository historyRepository;
    private final UserRepository userRepository;
    private final EntityManager em;

    public LoginHistoryController(
            LoginHistoryRepository historyRepository,
            UserRepository userRepository,
            EntityManager em) {

        this.historyRepository = historyRepository;
        this.userRepository = userRepository;
        this.em = em;
    }

    @GetMapping("/login-history")
    public String loginHistory(
            Principal principal,
            Model model,
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "ALL") String status,
            @RequestParam(defaultValue = "0") int page) {

        // Backend admin-only protection
        boolean admin = userRepository
                .findByUsername(principal.getName())
                .map(user -> user.isSuperuser)
                .orElse(false);

        if (!admin) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not authorized to view login history."
            );
        }

        List<LoginHistory> allRecords =
                historyRepository.findAllByOrderByLoginAtDesc();

        long totalAttempts = allRecords.size();

        long successfulLogins = allRecords.stream()
                .filter(h -> "SUCCESS".equalsIgnoreCase(h.status))
                .count();

        long failedLogins = allRecords.stream()
                .filter(h -> "FAILED".equalsIgnoreCase(h.status))
                .count();

        // Search and status filtering
        String search = q.trim().toLowerCase();
        String selectedStatus = status.toUpperCase();

        List<LoginHistory> filtered = allRecords.stream()
                .filter(h -> search.isEmpty()
                        || (h.username != null &&
                        h.username.toLowerCase().contains(search))
                        || (h.ipAddress != null &&
                        h.ipAddress.toLowerCase().contains(search)))
                .filter(h -> "ALL".equals(selectedStatus)
                        || selectedStatus.equalsIgnoreCase(h.status))
                .collect(Collectors.toList());

        // Pagination
        int pageSize = 10;
        int totalPages = Math.max(
                1, (int) Math.ceil(filtered.size() / (double) pageSize)
        );

        int currentPage = Math.max(0,
                Math.min(page, totalPages - 1));

        int start = currentPage * pageSize;
        int end = Math.min(start + pageSize, filtered.size());

        List<LoginHistory> pageRecords =
                filtered.subList(start, end);

        model.addAttribute("records", pageRecords);
        model.addAttribute("totalAttempts", totalAttempts);
        model.addAttribute("successfulLogins", successfulLogins);
        model.addAttribute("failedLogins", failedLogins);

        model.addAttribute("q", q);
        model.addAttribute("status", selectedStatus);
        model.addAttribute("currentPage", currentPage);
        model.addAttribute("totalPages", totalPages);
        model.addAttribute("totalRecords", filtered.size());

        // Total invoices generated
        Long totalInvoices = em.createQuery(
                "select count(i) from Invoice i", Long.class
        ).getSingleResult();

// Invoice count grouped by creator
        List<Object[]> invoiceRows = em.createQuery(
                "select i.createdByUsername, count(i) " +
                        "from Invoice i " +
                        "group by i.createdByUsername",
                Object[].class
        ).getResultList();

        Map<String, Long> invoiceCounts = new LinkedHashMap<>();

        for (Object[] row : invoiceRows) {
            String username = (String) row[0];
            Long count = (Long) row[1];

            String displayName = (username == null || username.isBlank())
                    ? "Unknown / Older Invoices"
                    : username;

            invoiceCounts.put(displayName, count);
        }

        model.addAttribute("totalInvoices", totalInvoices);
        model.addAttribute("invoiceCounts", invoiceCounts);
        return "login-history";
    }
}

