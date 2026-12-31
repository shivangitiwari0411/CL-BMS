
package com.clbms.service;

import com.clbms.entity.*;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.*;

@Service
@Transactional(readOnly = true)
public class EmployeePerformanceService {

    private static final ZoneId ZONE =
            ZoneId.of("Asia/Kolkata");

    private final EntityManager em;

    public EmployeePerformanceService(EntityManager em) {
        this.em = em;
    }

    public record InvoiceActivity(
            Long id,
            String number,
            String company,
            LocalDate issueDate,
            String status,
            BigDecimal amount
    ) {}

    public record PaymentActivity(
            Long id,
            String invoiceNumber,
            String company,
            LocalDate paidOn,
            String method,
            BigDecimal amount
    ) {}

    public record FollowUpActivity(
            Long id,
            String company,
            String channel,
            String status,
            LocalDate createdDate,
            LocalDate dueDate
    ) {}

    public record PerformanceData(
            User employee,
            String period,
            LocalDate selectedDate,

            long totalInvoices,
            BigDecimal invoiceValue,

            long totalPayments,
            BigDecimal paymentValue,

            long totalFollowups,
            long completedFollowups,
            long pendingFollowups,
            long cancelledFollowups,

            List<InvoiceActivity> invoices,
            List<PaymentActivity> payments,
            List<FollowUpActivity> followups,

            List<String> chartLabels,
            List<BigDecimal> chartInvoiceValues,
            List<BigDecimal> chartPaymentValues,
            List<Long> chartFollowupCounts
    ) {}

    public PerformanceData getPerformance(
            Long employeeId,
            String period,
            LocalDate selectedDate) {

        User employee = em.find(User.class, employeeId);

        if (employee == null) {
            throw new IllegalArgumentException("Employee not found.");
        }

        if (selectedDate == null) {
            selectedDate = LocalDate.now(ZONE);
        }

        if (!List.of("day", "week", "month", "year", "all")
                .contains(period)) {
            period = "year";
        }

        LocalDate start = null;
        LocalDate end = null;

        switch (period) {
            case "day" -> {
                start = selectedDate;
                end = selectedDate.plusDays(1);
            }
            case "week" -> {
                start = selectedDate.with(
                        TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                end = start.plusWeeks(1);
            }
            case "month" -> {
                start = selectedDate.withDayOfMonth(1);
                end = start.plusMonths(1);
            }
            case "year" -> {
                start = selectedDate.withDayOfYear(1);
                end = start.plusYears(1);
            }
        }

        final LocalDate rangeStart = start;
        final LocalDate rangeEnd = end;

        List<Invoice> allInvoices = em.createQuery(
                        "from Invoice i where i.createdByUsername = :username " +
                                "order by i.issueDate desc, i.id desc",
                        Invoice.class)
                .setParameter("username", employee.username)
                .getResultList();

        List<Payment> allPayments = em.createQuery(
                        "from Payment p where p.createdBy = :employee " +
                                "order by p.paidOn desc, p.id desc",
                        Payment.class)
                .setParameter("employee", employee)
                .getResultList();

        List<FollowUp> allFollowups = em.createQuery(
                        "from FollowUp f where f.assignedTo = :employee " +
                                "order by f.createdAt desc, f.id desc",
                        FollowUp.class)
                .setParameter("employee", employee)
                .getResultList();

        List<Invoice> invoices = allInvoices.stream()
                .filter(i -> inRange(i.issueDate, rangeStart, rangeEnd))
                .toList();

        List<Payment> payments = allPayments.stream()
                .filter(p -> inRange(p.paidOn, rangeStart, rangeEnd))
                .toList();

        List<FollowUp> followups = allFollowups.stream()
                .filter(f -> {
                    LocalDate createdDate = f.createdAt == null
                            ? null
                            : LocalDateTime.ofInstant(f.createdAt, ZONE)
                            .toLocalDate();

                    return inRange(createdDate, rangeStart, rangeEnd);
                })
                .toList();

        BigDecimal invoiceValue = invoices.stream()
                .map(i -> zero(i.amount))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal paymentValue = payments.stream()
                .map(p -> zero(p.amount))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        long completed = followups.stream()
                .filter(f -> "Completed".equalsIgnoreCase(f.status))
                .count();

        long pending = followups.stream()
                .filter(f -> "Pending".equalsIgnoreCase(f.status))
                .count();

        long cancelled = followups.stream()
                .filter(f -> "Cancelled".equalsIgnoreCase(f.status))
                .count();

        List<InvoiceActivity> invoiceRows = invoices.stream()
                .map(i -> new InvoiceActivity(
                        i.id,
                        safe(i.number),
                        i.company == null ? "" : safe(i.company.name),
                        i.issueDate,
                        safe(i.status),
                        zero(i.amount)
                ))
                .toList();

        List<PaymentActivity> paymentRows = payments.stream()
                .map(p -> new PaymentActivity(
                        p.id,
                        p.invoice == null ? "" : safe(p.invoice.number),
                        p.invoice == null || p.invoice.company == null
                                ? ""
                                : safe(p.invoice.company.name),
                        p.paidOn,
                        safe(p.method),
                        zero(p.amount)
                ))
                .toList();

        List<FollowUpActivity> followupRows = followups.stream()
                .map(f -> new FollowUpActivity(
                        f.id,
                        f.company == null ? "" : safe(f.company.name),
                        safe(f.channel),
                        safe(f.status),
                        f.createdAt == null ? null
                                : LocalDateTime.ofInstant(f.createdAt, ZONE)
                                .toLocalDate(),
                        f.dueAt == null ? null
                                : LocalDateTime.ofInstant(f.dueAt, ZONE)
                                .toLocalDate()
                ))
                .toList();

        List<LocalDate> buckets = createBuckets(
                period, selectedDate, invoices, payments, followups);

        List<String> labels = new ArrayList<>();
        List<BigDecimal> invoiceChart = new ArrayList<>();
        List<BigDecimal> paymentChart = new ArrayList<>();
        List<Long> followupChart = new ArrayList<>();

        for (LocalDate bucket : buckets) {

            LocalDate bucketEnd;

            if ("year".equals(period)) {
                bucketEnd = bucket.plusMonths(1);
                labels.add(bucket.getMonth().toString()
                        .substring(0, 3) + " " + bucket.getYear());
            } else {
                bucketEnd = bucket.plusDays(1);
                labels.add(bucket.toString());
            }

            BigDecimal invoiceTotal = invoices.stream()
                    .filter(i -> inRange(i.issueDate, bucket, bucketEnd))
                    .map(i -> zero(i.amount))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            BigDecimal paymentTotal = payments.stream()
                    .filter(p -> inRange(p.paidOn, bucket, bucketEnd))
                    .map(p -> zero(p.amount))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            long followupCount = followups.stream()
                    .filter(f -> {
                        LocalDate created = f.createdAt == null ? null
                                : LocalDateTime.ofInstant(f.createdAt, ZONE)
                                .toLocalDate();

                        return inRange(created, bucket, bucketEnd);
                    })
                    .count();

            invoiceChart.add(invoiceTotal);
            paymentChart.add(paymentTotal);
            followupChart.add(followupCount);
        }

        return new PerformanceData(
                employee,
                period,
                selectedDate,

                invoices.size(),
                invoiceValue,

                payments.size(),
                paymentValue,

                followups.size(),
                completed,
                pending,
                cancelled,

                invoiceRows,
                paymentRows,
                followupRows,

                labels,
                invoiceChart,
                paymentChart,
                followupChart
        );
    }

    private List<LocalDate> createBuckets(
            String period,
            LocalDate selectedDate,
            List<Invoice> invoices,
            List<Payment> payments,
            List<FollowUp> followups) {

        List<LocalDate> buckets = new ArrayList<>();

        if ("day".equals(period)) {
            buckets.add(selectedDate);
            return buckets;
        }

        if ("week".equals(period)) {
            LocalDate monday = selectedDate.with(
                    TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));

            for (int i = 0; i < 7; i++) {
                buckets.add(monday.plusDays(i));
            }
            return buckets;
        }

        if ("month".equals(period)) {
            LocalDate first = selectedDate.withDayOfMonth(1);

            for (int i = 0; i < first.lengthOfMonth(); i++) {
                buckets.add(first.plusDays(i));
            }
            return buckets;
        }

        if ("year".equals(period)) {
            LocalDate first = selectedDate.withDayOfYear(1);

            for (int i = 0; i < 12; i++) {
                buckets.add(first.plusMonths(i));
            }
            return buckets;
        }

        // All-time: show monthly activity across the employee's history.
        List<LocalDate> dates = new ArrayList<>();

        invoices.forEach(i -> {
            if (i.issueDate != null) dates.add(i.issueDate);
        });

        payments.forEach(p -> {
            if (p.paidOn != null) dates.add(p.paidOn);
        });

        followups.forEach(f -> {
            if (f.createdAt != null) {
                dates.add(LocalDateTime.ofInstant(f.createdAt, ZONE)
                        .toLocalDate());
            }
        });

        LocalDate first = dates.stream()
                .min(LocalDate::compareTo)
                .orElse(LocalDate.now(ZONE));

        LocalDate last = dates.stream()
                .max(LocalDate::compareTo)
                .orElse(LocalDate.now(ZONE));

        LocalDate current = first.withDayOfMonth(1);
        LocalDate lastMonth = last.withDayOfMonth(1);

        while (!current.isAfter(lastMonth)) {
            buckets.add(current);
            current = current.plusMonths(1);
        }

        return buckets;
    }

    private boolean inRange(
            LocalDate value,
            LocalDate start,
            LocalDate end) {

        if (value == null) return false;

        return (start == null || !value.isBefore(start))
                && (end == null || value.isBefore(end));
    }

    private BigDecimal zero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }
}

