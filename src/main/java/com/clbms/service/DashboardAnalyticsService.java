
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

    public Map<String, Object> reportsData(int year) {

        Map<String, Object> data = new HashMap<>();

        LocalDate yearStart = LocalDate.of(year, 1, 1);
        LocalDate yearEnd = yearStart.plusYears(1);

        Instant instantStart = yearStart.atStartOfDay(ZONE).toInstant();
        Instant instantEnd = yearEnd.atStartOfDay(ZONE).toInstant();

        // --------------------------------
        // 1. COMPANY REPORTS
        // --------------------------------

        List<Map<String, Object>> companies = new ArrayList<>();

        for (Object[] row : em.createQuery(
                "select c.id, c.name, c.sector, c.city, c.status, c.createdAt " +
                        "from Company c order by c.createdAt desc",
                Object[].class
        ).getResultList()) {

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", row[0]);
            item.put("name", row[1]);
            item.put("sector", row[2]);
            item.put("city", row[3]);
            item.put("status", row[4]);
            item.put("createdAt", row[5]);

            companies.add(item);
        }

        Long newCompanies = em.createQuery(
                        "select count(c) from Company c " +
                                "where c.createdAt >= :start and c.createdAt < :end",
                        Long.class
                ).setParameter("start", instantStart)
                .setParameter("end", instantEnd)
                .getSingleResult();

        data.put("companyReports", companies);
        data.put("totalCompanies", (long) companies.size());
        data.put("yearlyNewCompanies", newCompanies);

        // --------------------------------
        // 2. INVOICE REPORTS
        // --------------------------------

        List<Map<String, Object>> invoices = new ArrayList<>();

        BigDecimal totalInvoiced = BigDecimal.ZERO;
        BigDecimal totalTds = BigDecimal.ZERO;

        for (Object[] row : em.createQuery(
                "select i.id, i.number, i.company.name, i.issueDate, " +
                        "i.dueDate, i.amount, i.tdsAmount, i.status, i.createdByUsername " +
                        "from Invoice i order by i.issueDate desc",
                Object[].class
        ).getResultList()) {

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", row[0]);
            item.put("number", row[1]);
            item.put("company", row[2]);
            item.put("issueDate", row[3]);
            item.put("dueDate", row[4]);
            item.put("amount", row[5]);
            item.put("tdsAmount", row[6]);
            item.put("status", row[7]);
            item.put("createdBy", row[8]);

            invoices.add(item);

            if (row[5] != null) {
                totalInvoiced = totalInvoiced.add((BigDecimal) row[5]);
            }

            if (row[6] != null) {
                totalTds = totalTds.add((BigDecimal) row[6]);
            }
        }

        Long yearlyInvoices = em.createQuery(
                        "select count(i) from Invoice i " +
                                "where i.issueDate >= :start and i.issueDate < :end",
                        Long.class
                ).setParameter("start", yearStart)
                .setParameter("end", yearEnd)
                .getSingleResult();

        data.put("invoiceReports", invoices);
        data.put("totalInvoices", (long) invoices.size());
        data.put("yearlyInvoices", yearlyInvoices);
        data.put("totalInvoiced", totalInvoiced);
        data.put("totalTds", totalTds);

        // --------------------------------
        // 3. PAYMENT REPORTS
        // --------------------------------

        List<Map<String, Object>> payments = new ArrayList<>();

        BigDecimal totalCollected = BigDecimal.ZERO;

        for (Object[] row : em.createQuery(
                "select p.id, p.invoice.number, p.invoice.company.name, " +
                        "p.paidOn, p.amount, p.method, p.reference " +
                        "from Payment p order by p.paidOn desc",
                Object[].class
        ).getResultList()) {

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", row[0]);
            item.put("invoiceNumber", row[1]);
            item.put("company", row[2]);
            item.put("paidOn", row[3]);
            item.put("amount", row[4]);
            item.put("method", row[5]);
            item.put("reference", row[6]);

            payments.add(item);

            if (row[4] != null) {
                totalCollected = totalCollected.add((BigDecimal) row[4]);
            }
        }

        BigDecimal yearlyCollected = em.createQuery(
                        "select sum(p.amount) from Payment p " +
                                "where p.paidOn >= :start and p.paidOn < :end",
                        BigDecimal.class
                ).setParameter("start", yearStart)
                .setParameter("end", yearEnd)
                .getSingleResult();

        data.put("paymentReports", payments);
        data.put("totalPayments", (long) payments.size());
        data.put("totalCollected", totalCollected);
        data.put("yearlyCollected",
                yearlyCollected == null ? BigDecimal.ZERO : yearlyCollected);

        data.put("outstandingAmount",
                totalInvoiced.subtract(totalCollected));

        // --------------------------------
        // 4. FOLLOW-UP REPORTS
        // --------------------------------

        List<Map<String, Object>> followups = new ArrayList<>();

        for (Object[] row : em.createQuery(
                "select f.id, f.company.name, f.dueAt, f.channel, " +
                        "f.status, f.notes, f.outcome " +
                        "from FollowUp f order by f.createdAt desc",
                Object[].class
        ).getResultList()) {

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", row[0]);
            item.put("company", row[1]);
            item.put("dueAt", row[2]);
            item.put("channel", row[3]);
            item.put("status", row[4]);
            item.put("notes", row[5]);
            item.put("outcome", row[6]);

            followups.add(item);
        }

        data.put("followupReports", followups);
        data.put("totalFollowups", (long) followups.size());

        // --------------------------------
        // 5. TRAINING REPORTS
        // --------------------------------

        List<Map<String, Object>> trainings = new ArrayList<>();

        BigDecimal totalTrainingFees = BigDecimal.ZERO;
        BigDecimal totalTrainingExpenses = BigDecimal.ZERO;

        for (Object[] row : em.createQuery(
                "select t.id, t.title, t.company.name, t.trainingType, " +
                        "t.startDate, t.endDate, t.trainer, t.participants, " +
                        "t.fee, t.expense, t.status " +
                        "from TrainingProgram t order by t.startDate desc",
                Object[].class
        ).getResultList()) {

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", row[0]);
            item.put("title", row[1]);
            item.put("company", row[2]);
            item.put("category", row[3]);
            item.put("startDate", row[4]);
            item.put("endDate", row[5]);
            item.put("trainer", row[6]);
            item.put("participants", row[7]);
            item.put("fee", row[8]);
            item.put("expense", row[9]);
            item.put("status", row[10]);

            trainings.add(item);

            if (row[8] != null) {
                totalTrainingFees = totalTrainingFees.add((BigDecimal) row[8]);
            }

            if (row[9] != null) {
                totalTrainingExpenses =
                        totalTrainingExpenses.add((BigDecimal) row[9]);
            }
        }

        data.put("trainingReports", trainings);
        data.put("totalTrainings", (long) trainings.size());
        data.put("totalTrainingFees", totalTrainingFees);
        data.put("totalTrainingExpenses", totalTrainingExpenses);

        // --------------------------------
        // 6. MONTHLY & YEARLY CHARTS
        // --------------------------------

        List<String> chartMonths = new ArrayList<>();

        List<BigDecimal> monthlyInvoiceAmounts = new ArrayList<>();
        List<BigDecimal> monthlyPaymentAmounts = new ArrayList<>();

        List<Long> monthlyCompanyCounts = new ArrayList<>();
        List<Long> monthlyFollowupCounts = new ArrayList<>();
        List<Long> monthlyTrainingCounts = new ArrayList<>();

        DateTimeFormatter monthFormatter =
                DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH);

        for (int month = 1; month <= 12; month++) {

            YearMonth current = YearMonth.of(year, month);

            LocalDate monthStart = current.atDay(1);
            LocalDate monthEnd = current.plusMonths(1).atDay(1);

            Instant monthInstantStart =
                    monthStart.atStartOfDay(ZONE).toInstant();

            Instant monthInstantEnd =
                    monthEnd.atStartOfDay(ZONE).toInstant();

            BigDecimal invoiceAmount = em.createQuery(
                            "select sum(i.amount) from Invoice i " +
                                    "where i.issueDate >= :start and i.issueDate < :end",
                            BigDecimal.class
                    ).setParameter("start", monthStart)
                    .setParameter("end", monthEnd)
                    .getSingleResult();

            BigDecimal paymentAmount = em.createQuery(
                            "select sum(p.amount) from Payment p " +
                                    "where p.paidOn >= :start and p.paidOn < :end",
                            BigDecimal.class
                    ).setParameter("start", monthStart)
                    .setParameter("end", monthEnd)
                    .getSingleResult();

            Long companyCount = em.createQuery(
                            "select count(c) from Company c " +
                                    "where c.createdAt >= :start and c.createdAt < :end",
                            Long.class
                    ).setParameter("start", monthInstantStart)
                    .setParameter("end", monthInstantEnd)
                    .getSingleResult();

            Long followupCount = em.createQuery(
                            "select count(f) from FollowUp f " +
                                    "where f.createdAt >= :start and f.createdAt < :end",
                            Long.class
                    ).setParameter("start", monthInstantStart)
                    .setParameter("end", monthInstantEnd)
                    .getSingleResult();

            Long trainingCount = em.createQuery(
                            "select count(t) from TrainingProgram t " +
                                    "where t.startDate >= :start and t.startDate < :end",
                            Long.class
                    ).setParameter("start", monthStart)
                    .setParameter("end", monthEnd)
                    .getSingleResult();

            chartMonths.add(current.format(monthFormatter));

            monthlyInvoiceAmounts.add(
                    invoiceAmount == null ? BigDecimal.ZERO : invoiceAmount);

            monthlyPaymentAmounts.add(
                    paymentAmount == null ? BigDecimal.ZERO : paymentAmount);

            monthlyCompanyCounts.add(companyCount);
            monthlyFollowupCounts.add(followupCount);
            monthlyTrainingCounts.add(trainingCount);
        }

        data.put("chartMonths", chartMonths);
        data.put("monthlyInvoiceAmounts", monthlyInvoiceAmounts);
        data.put("monthlyPaymentAmounts", monthlyPaymentAmounts);
        data.put("monthlyCompanyCounts", monthlyCompanyCounts);
        data.put("monthlyFollowupCounts", monthlyFollowupCounts);
        data.put("monthlyTrainingCounts", monthlyTrainingCounts);

        data.put("reportYear", year);

        return data;
    }
    public Map<String, Object> reportsData(String period, LocalDate selectedDate) {

        Map<String, Object> data = new HashMap<>();

        LocalDate start = null;
        LocalDate end = null;

        switch (period) {
            case "day" -> {
                start = selectedDate;
                end = selectedDate.plusDays(1);
            }
            case "week" -> {
                start = selectedDate.with(
                        java.time.temporal.TemporalAdjusters.previousOrSame(
                                DayOfWeek.MONDAY
                        )
                );
                end = start.plusDays(7);
            }
            case "month" -> {
                start = selectedDate.withDayOfMonth(1);
                end = start.plusMonths(1);
            }
            case "year" -> {
                start = LocalDate.of(selectedDate.getYear(), 1, 1);
                end = start.plusYears(1);
            }
            case "all" -> {
                // Null boundaries mean all available records.
            }
        }

        final LocalDate rangeStart = start;
        final LocalDate rangeEnd = end;

        data.put("reportPeriod", period);
        data.put("reportStart", rangeStart);
        data.put("reportEnd", rangeEnd == null ? null : rangeEnd.minusDays(1));

        // --------------------------------
        // 1. COMPANY REPORTS
        // --------------------------------

        List<Map<String, Object>> companies = new ArrayList<>();

        for (Object[] row : em.createQuery(
                "select c.id, c.name, c.sector, c.city, c.status, c.createdAt " +
                        "from Company c order by c.createdAt desc",
                Object[].class
        ).getResultList()) {

            Instant createdAt = (Instant) row[5];
            LocalDate recordDate = createdAt == null
                    ? null
                    : createdAt.atZone(ZONE).toLocalDate();

            if (!isWithinRange(recordDate, rangeStart, rangeEnd)) {
                continue;
            }

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", row[0]);
            item.put("name", row[1]);
            item.put("sector", row[2]);
            item.put("city", row[3]);
            item.put("status", row[4]);
            item.put("createdAt", row[5]);
            item.put("_date", recordDate);

            companies.add(item);
        }

        data.put("companyReports", companies);
        data.put("totalCompanies", (long) companies.size());

        // --------------------------------
        // 2. INVOICE REPORTS
        // --------------------------------

        List<Map<String, Object>> invoices = new ArrayList<>();

        BigDecimal totalInvoiced = BigDecimal.ZERO;
        BigDecimal totalTds = BigDecimal.ZERO;

        for (Object[] row : em.createQuery(
                "select i.id, i.number, i.company.name, i.issueDate, " +
                        "i.dueDate, i.amount, i.tdsAmount, i.status, i.createdByUsername " +
                        "from Invoice i order by i.issueDate desc",
                Object[].class
        ).getResultList()) {

            LocalDate issueDate = (LocalDate) row[3];

            if (!isWithinRange(issueDate, rangeStart, rangeEnd)) {
                continue;
            }

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", row[0]);
            item.put("number", row[1]);
            item.put("company", row[2]);
            item.put("issueDate", row[3]);
            item.put("dueDate", row[4]);
            item.put("amount", row[5]);
            item.put("tdsAmount", row[6]);
            item.put("status", row[7]);
            item.put("createdBy", row[8]);
            item.put("_date", issueDate);

            invoices.add(item);

            if (row[5] != null) {
                totalInvoiced = totalInvoiced.add((BigDecimal) row[5]);
            }

            if (row[6] != null) {
                totalTds = totalTds.add((BigDecimal) row[6]);
            }
        }

        data.put("invoiceReports", invoices);
        data.put("totalInvoices", (long) invoices.size());
        data.put("totalInvoiced", totalInvoiced);
        data.put("totalTds", totalTds);

        // --------------------------------
        // 3. PAYMENT REPORTS
        // --------------------------------

        List<Map<String, Object>> payments = new ArrayList<>();

        BigDecimal totalCollected = BigDecimal.ZERO;

        for (Object[] row : em.createQuery(
                "select p.id, p.invoice.number, p.invoice.company.name, " +
                        "p.paidOn, p.amount, p.method, p.reference " +
                        "from Payment p order by p.paidOn desc",
                Object[].class
        ).getResultList()) {

            LocalDate paidOn = (LocalDate) row[3];

            if (!isWithinRange(paidOn, rangeStart, rangeEnd)) {
                continue;
            }

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", row[0]);
            item.put("invoiceNumber", row[1]);
            item.put("company", row[2]);
            item.put("paidOn", row[3]);
            item.put("amount", row[4]);
            item.put("method", row[5]);
            item.put("reference", row[6]);
            item.put("_date", paidOn);

            payments.add(item);

            if (row[4] != null) {
                totalCollected = totalCollected.add((BigDecimal) row[4]);
            }
        }

        data.put("paymentReports", payments);
        data.put("totalPayments", (long) payments.size());
        data.put("totalCollected", totalCollected);

        // This is the difference between invoices issued and payments received
        // in the selected period. It is not an invoice-by-invoice balance.
        data.put("netDifference", totalInvoiced.subtract(totalCollected));

        // --------------------------------
        // 4. FOLLOW-UP REPORTS
        // --------------------------------

        List<Map<String, Object>> followups = new ArrayList<>();

        for (Object[] row : em.createQuery(
                "select f.id, f.company.name, f.dueAt, f.channel, " +
                        "f.status, f.notes, f.outcome, f.createdAt " +
                        "from FollowUp f order by f.createdAt desc",
                Object[].class
        ).getResultList()) {

            Instant createdAt = (Instant) row[7];
            LocalDate recordDate = createdAt == null
                    ? null
                    : createdAt.atZone(ZONE).toLocalDate();

            if (!isWithinRange(recordDate, rangeStart, rangeEnd)) {
                continue;
            }

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", row[0]);
            item.put("company", row[1]);
            item.put("dueAt", row[2]);
            item.put("channel", row[3]);
            item.put("status", row[4]);
            item.put("notes", row[5]);
            item.put("outcome", row[6]);
            item.put("createdAt", row[7]);
            item.put("_date", recordDate);

            followups.add(item);
        }

        data.put("followupReports", followups);
        data.put("totalFollowups", (long) followups.size());

        // --------------------------------
        // 5. TRAINING REPORTS
        // --------------------------------

        List<Map<String, Object>> trainings = new ArrayList<>();

        BigDecimal totalTrainingFees = BigDecimal.ZERO;
        BigDecimal totalTrainingExpenses = BigDecimal.ZERO;

        for (Object[] row : em.createQuery(
                "select t.id, t.title, t.company.name, t.trainingType, " +
                        "t.startDate, t.endDate, t.trainer, t.participants, " +
                        "t.fee, t.expense, t.status " +
                        "from TrainingProgram t order by t.startDate desc",
                Object[].class
        ).getResultList()) {

            LocalDate trainingDate = (LocalDate) row[4];

            if (!isWithinRange(trainingDate, rangeStart, rangeEnd)) {
                continue;
            }

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", row[0]);
            item.put("title", row[1]);
            item.put("company", row[2]);
            item.put("category", row[3]);
            item.put("startDate", row[4]);
            item.put("endDate", row[5]);
            item.put("trainer", row[6]);
            item.put("participants", row[7]);
            item.put("fee", row[8]);
            item.put("expense", row[9]);
            item.put("status", row[10]);
            item.put("_date", trainingDate);

            trainings.add(item);

            if (row[8] != null) {
                totalTrainingFees =
                        totalTrainingFees.add((BigDecimal) row[8]);
            }

            if (row[9] != null) {
                totalTrainingExpenses =
                        totalTrainingExpenses.add((BigDecimal) row[9]);
            }
        }

        data.put("trainingReports", trainings);
        data.put("totalTrainings", (long) trainings.size());
        data.put("totalTrainingFees", totalTrainingFees);
        data.put("totalTrainingExpenses", totalTrainingExpenses);

        // --------------------------------
        // 6. CHART DATA FOR SELECTED PERIOD
        // --------------------------------

        List<String> labels = new ArrayList<>();
        List<String> bucketKeys = new ArrayList<>();

        if (period.equals("all")) {
            labels.add("All-time");
            bucketKeys.add("ALL");
        } else if (period.equals("year")) {
            for (int month = 1; month <= 12; month++) {
                YearMonth ym = YearMonth.of(selectedDate.getYear(), month);
                labels.add(ym.format(
                        DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH)
                ));
                bucketKeys.add(ym.toString());
            }
        } else {
            for (LocalDate d = rangeStart; d.isBefore(rangeEnd); d = d.plusDays(1)) {
                labels.add(d.format(
                        DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH)
                ));
                bucketKeys.add(d.toString());
            }
        }

        Map<String, BigDecimal> invoiceBuckets = new LinkedHashMap<>();
        Map<String, BigDecimal> paymentBuckets = new LinkedHashMap<>();
        Map<String, Long> companyBuckets = new LinkedHashMap<>();
        Map<String, Long> followupBuckets = new LinkedHashMap<>();
        Map<String, Long> trainingBuckets = new LinkedHashMap<>();

        for (String key : bucketKeys) {
            invoiceBuckets.put(key, BigDecimal.ZERO);
            paymentBuckets.put(key, BigDecimal.ZERO);
            companyBuckets.put(key, 0L);
            followupBuckets.put(key, 0L);
            trainingBuckets.put(key, 0L);
        }

        for (Map<String, Object> item : invoices) {
            LocalDate d = (LocalDate) item.get("_date");
            String key = chartBucketKey(period, d);
            if (invoiceBuckets.containsKey(key) && item.get("amount") != null) {
                invoiceBuckets.merge(key, (BigDecimal) item.get("amount"), BigDecimal::add);
            }
        }

        for (Map<String, Object> item : payments) {
            LocalDate d = (LocalDate) item.get("_date");
            String key = chartBucketKey(period, d);
            if (paymentBuckets.containsKey(key) && item.get("amount") != null) {
                paymentBuckets.merge(key, (BigDecimal) item.get("amount"), BigDecimal::add);
            }
        }

        for (Map<String, Object> item : companies) {
            String key = chartBucketKey(period, (LocalDate) item.get("_date"));
            if (companyBuckets.containsKey(key)) {
                companyBuckets.merge(key, 1L, Long::sum);
            }
        }

        for (Map<String, Object> item : followups) {
            String key = chartBucketKey(period, (LocalDate) item.get("_date"));
            if (followupBuckets.containsKey(key)) {
                followupBuckets.merge(key, 1L, Long::sum);
            }
        }

        for (Map<String, Object> item : trainings) {
            String key = chartBucketKey(period, (LocalDate) item.get("_date"));
            if (trainingBuckets.containsKey(key)) {
                trainingBuckets.merge(key, 1L, Long::sum);
            }
        }

        data.put("chartMonths", labels);
        data.put("monthlyInvoiceAmounts", new ArrayList<>(invoiceBuckets.values()));
        data.put("monthlyPaymentAmounts", new ArrayList<>(paymentBuckets.values()));
        data.put("monthlyCompanyCounts", new ArrayList<>(companyBuckets.values()));
        data.put("monthlyFollowupCounts", new ArrayList<>(followupBuckets.values()));
        data.put("monthlyTrainingCounts", new ArrayList<>(trainingBuckets.values()));

        data.put("reportYear", selectedDate.getYear());

        return data;
    }

    private boolean isWithinRange(
            LocalDate date,
            LocalDate start,
            LocalDate end) {

        if (date == null) {
            return false;
        }

        if (start == null || end == null) {
            return true;
        }

        return !date.isBefore(start) && date.isBefore(end);
    }

    private String chartBucketKey(String period, LocalDate date) {

        if (period.equals("all")) {
            return "ALL";
        }

        if (date == null) {
            return "";
        }

        if (period.equals("year")) {
            return YearMonth.from(date).toString();
        }

        return date.toString();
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

