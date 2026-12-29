
package com.clbms.controller;

import com.clbms.entity.Invoice;
import com.clbms.repository.UserRepository;

import jakarta.persistence.EntityManager;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Controller
public class InvoiceHistoryController {

    private final EntityManager em;
    private final UserRepository userRepository;

    public InvoiceHistoryController(
            EntityManager em,
            UserRepository userRepository) {
        this.em = em;
        this.userRepository = userRepository;
    }

    @GetMapping("/invoice-history")
    public String invoiceHistory(
            Principal principal,
            Model model,
            @RequestParam(defaultValue = "") String q) {

        // Admin-only protection
        boolean admin = userRepository
                .findByUsername(principal.getName())
                .map(user -> user.isSuperuser)
                .orElse(false);

        if (!admin) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not authorized to view invoice history."
            );
        }

        // Fetch all invoices
        List<Invoice> allInvoices = em.createQuery(
                "from Invoice i order by i.createdAt desc",
                Invoice.class
        ).getResultList();

        // Total invoice count
        long totalInvoices = allInvoices.size();

        // Invoice count grouped by creator
        Map<String, Long> invoiceCounts = allInvoices.stream()
                .collect(Collectors.groupingBy(
                        invoice -> invoice.createdByUsername == null
                                || invoice.createdByUsername.isBlank()
                                ? "Unknown / Older Invoices"
                                : invoice.createdByUsername,
                        LinkedHashMap::new,
                        Collectors.counting()
                ));

        // Sort users by invoice count (highest first)
        Map<String, Long> sortedCounts = invoiceCounts.entrySet()
                .stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (a, b) -> a,
                        LinkedHashMap::new
                ));

        // Search invoice number, company or creator
        String search = q.trim().toLowerCase();

        List<Invoice> filteredInvoices = allInvoices.stream()
                .filter(invoice -> search.isEmpty()
                        || (invoice.number != null
                        && invoice.number.toLowerCase().contains(search))
                        || (invoice.company != null
                        && invoice.company.name != null
                        && invoice.company.name.toLowerCase().contains(search))
                        || (invoice.createdByUsername != null
                        && invoice.createdByUsername.toLowerCase().contains(search)))
                .collect(Collectors.toList());

        model.addAttribute("invoices", filteredInvoices);
        model.addAttribute("invoiceCounts", sortedCounts);
        model.addAttribute("totalInvoices", totalInvoices);
        model.addAttribute("filteredTotal", filteredInvoices.size());
        model.addAttribute("q", q);

        return "invoice-history";
    }
}
