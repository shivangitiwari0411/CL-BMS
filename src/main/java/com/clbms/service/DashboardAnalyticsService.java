
package com.clbms.service;

import com.clbms.entity.*;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
@Transactional(readOnly = true)
public class DashboardAnalyticsService {

    private final EntityManager em;

    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");

    public DashboardAnalyticsService(EntityManager em) {
        this.em = em;
    }

    public Map<String, Object> dashboardData() {

        Map<String, Object> data = new HashMap<>();

        // --------------------------------
        // 1. MONTHLY REVENUE
        // --------------------------------

        List<String> months = new ArrayList<>();
        List<BigDecimal> invoiced = new ArrayList<>();
        List<BigDecimal> collected = new ArrayList<>();
        List<Long> clients = new ArrayList<>();

        YearMonth currentMonth = YearMonth.now(ZONE);
        YearMonth firstMonth = currentMonth.minusMonths(5);

        Map<YearMonth, BigDecimal> invoiceMap = new HashMap<>();
        Map<YearMonth, BigDecimal> paymentMap = new HashMap<>();
        Map<YearMonth, Long> clientMap = new HashMap<>();

        for (Object[] row : em.createQuery(
                "select i.issueDate, i.amount from Invoice i",
                Object[].class).getResultList()) {

            LocalDate date = (LocalDate) row[0];
            BigDecimal amount = (BigDecimal) row[1];

            if (date != null && amount != null) {
                YearMonth month = YearMonth.from(date);
                invoiceMap.merge(month, amount, BigDecimal::add);
            }
        }

        for (Object[] row : em.createQuery(
                "select p.paidOn, p.amount from Payment p",
                Object[].class).getResultList()) {

            LocalDate date = (LocalDate) row[0];
            BigDecimal amount = (BigDecimal) row[1];

            if (date != null && amount != null) {
                YearMonth month = YearMonth.from(date);
                paymentMap.merge(month, amount, BigDecimal::add);
            }
        }

        for (Instant createdAt : em.createQuery(
                "select c.createdAt from Company c",
                Instant.class
        ).getResultList()) {

            if (createdAt != null) {
                YearMonth month = YearMonth.from(
                        createdAt.atZone(ZONE)
                );

                clientMap.merge(month, 1L, Long::sum);
            }
        }

        DateTimeFormatter formatter =
                DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH);

        for (int i = 0; i < 6; i++) {

            YearMonth month = firstMonth.plusMonths(i);

            months.add(month.format(formatter));

            invoiced.add(
                    invoiceMap.getOrDefault(month, BigDecimal.ZERO)
            );

            collected.add(
                    paymentMap.getOrDefault(month, BigDecimal.ZERO)
            );

            clients.add(
                    clientMap.getOrDefault(month, 0L)
            );
        }

        data.put("monthlyLabels", months);
        data.put("monthlyInvoiced", invoiced);
        data.put("monthlyCollected", collected);
        data.put("monthlyClients", clients);

        // --------------------------------
        // 2. INVOICE STATUS
        // --------------------------------

        addGroupedData(data, "invoiceLabels", "invoiceValues",
                "select i.status, count(i) from Invoice i group by i.status");

        // --------------------------------
        // 3. QUOTATION STATUS
        // --------------------------------

        addGroupedData(data, "quotationLabels", "quotationValues",
                "select q.status, count(q) from Quotation q group by q.status");

        // --------------------------------
        // 4. FOLLOW-UP STATUS
        // --------------------------------

        addGroupedData(data, "followupLabels", "followupValues",
                "select f.status, count(f) from FollowUp f group by f.status");

        // --------------------------------
        // 5. TRAINING CATEGORY
        // --------------------------------

        addGroupedData(data, "trainingLabels", "trainingValues",
                "select t.trainingType, count(t) from TrainingProgram t group by t.trainingType");

        // --------------------------------
        // 6. TRAINING STATUS
        // --------------------------------

        addGroupedData(data, "trainingStatusLabels", "trainingStatusValues",
                "select t.status, count(t) from TrainingProgram t group by t.status");

        return data;
    }

    private void addGroupedData(
            Map<String, Object> data,
            String labelsKey,
            String valuesKey,
            String jpql) {

        List<String> labels = new ArrayList<>();
        List<Long> values = new ArrayList<>();

        List<Object[]> results = em.createQuery(
                jpql, Object[].class
        ).getResultList();

        for (Object[] row : results) {

            labels.add(
                    row[0] == null ? "Not specified" : row[0].toString()
            );

            values.add(((Number) row[1]).longValue());
        }

        data.put(labelsKey, labels);
        data.put(valuesKey, values);
    }
}

