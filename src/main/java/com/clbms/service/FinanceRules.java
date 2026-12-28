package com.clbms.service;
import com.clbms.entity.*;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Rules from QuotationForm, InvoiceForm, PaymentForm and the model save() methods. */
@Component
public class FinanceRules {
  private final EntityManager em;
  FinanceRules(EntityManager em) { this.em = em; }

  static ResponseStatusException bad(String msg) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, msg); }

  private long count(String jpql, Object... args) {
    var q = em.createQuery("select count(x) " + jpql, Long.class);
    for (int i = 0; i < args.length; i++) q.setParameter(i + 1, args[i]);
    return q.getSingleResult();
  }
  public BigDecimal paid(Invoice i) {
    return em.createQuery("select coalesce(sum(p.amount), 0) from Payment p where p.invoice = :i", BigDecimal.class)
        .setParameter("i", i).getSingleResult();
  }
  private static void positive(BigDecimal v) {
    if (v.compareTo(new BigDecimal("0.01")) < 0) throw bad("Amount must be at least 0.01");
  }
  private String next(String prefix) {
    String key = prefix + "-" + LocalDate.now().getYear();
    var seq = em.createQuery("from NumberSequence n where n.seqKey = :k", NumberSequence.class).setParameter("k", key)
        .setLockMode(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE).getResultStream().findFirst().orElseGet(() -> {
          var n = new NumberSequence(); n.seqKey = key; em.persist(n); return n;
        });
    return "%s-%04d".formatted(key, ++seq.last);
  }

  /** old: values before editing (null values for a new record). */
  public void check(Base b, java.util.Map<String, Object> old) {
    long self = b.id == null ? -1 : b.id;
    if (b instanceof Quotation q) {
      positive(q.amount);
      q.title = q.title.replaceAll("\\s+", " ");
      if (q.validUntil != null && q.validUntil.isBefore(LocalDate.now()) && !q.validUntil.equals(old.get("validUntil")))
        throw bad("Validity date cannot be in the past.");
      if (count("from Quotation x where x.company = ?1 and lower(x.title) = lower(?2) and x.amount = ?3 and x.status not in ('Rejected','Expired') and x.id <> ?4",
          q.company, q.title, q.amount, self) > 0)
        throw bad("An open quotation with the same company, title and amount already exists.");
      if (b.id != null && count("from Invoice x where x.quotation = ?1 and x.status <> 'Cancelled'", q) > 0
          && (q.company != old.get("company") || q.amount.compareTo((BigDecimal) old.get("amount")) != 0))
        throw bad("An invoice is linked, so company and amount cannot be changed.");
      if (q.reference == null) q.reference = next("QT");
    }
    if (b instanceof Invoice i) {
      positive(i.amount);
      if (i.tdsAmount == null) i.tdsAmount = BigDecimal.ZERO;
      if (i.tdsAmount.compareTo(i.amount) > 0) throw bad("TDS cannot be more than the invoice amount.");
      if (i.dueDate.isBefore(i.issueDate)) throw bad("Due date cannot be before the issue date.");
      BigDecimal paid = b.id == null ? BigDecimal.ZERO : paid(i);
      if (paid.signum() > 0 && i.amount.subtract(i.tdsAmount).compareTo(paid) < 0)
        throw bad("Amount minus TDS cannot be below the payments already received.");
      if (paid.signum() > 0 && (i.status.equals("Draft") || i.status.equals("Cancelled")))
        throw bad("Delete the payments first to change status to Draft or Cancelled.");
      if (i.quotation != null) {
        if (!i.quotation.company.id.equals(i.company.id)) throw bad("This quotation belongs to a different company.");
        if (count("from Invoice x where x.quotation = ?1 and x.status <> 'Cancelled' and x.id <> ?2", i.quotation, self) > 0)
          throw bad("An invoice already exists for this quotation.");
        if (b.id == null && (i.quotation.status.equals("Rejected") || i.quotation.status.equals("Expired")))
          throw bad("A rejected or expired quotation cannot be invoiced.");
      }
      if (i.number == null) i.number = next("INV");
      if (b.id != null) refresh(i);
    }
    if (b instanceof Payment p) {
      positive(p.amount);
      em.lock(p.invoice, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
      if (p.paidOn.isAfter(LocalDate.now())) throw bad("Payment date cannot be in the future.");
      if (p.method.equals("Other") && p.methodOther.isBlank()) throw bad("Specify the payment method.");
      p.reference = p.reference.replaceAll("\\s+", " ");
      if (p.invoice.status.equals("Draft") || p.invoice.status.equals("Cancelled"))
        throw bad("Payments cannot be recorded against a draft or cancelled invoice.");
      BigDecimal others = em.createQuery("select coalesce(sum(x.amount), 0) from Payment x where x.invoice = :i and x.id <> :id", BigDecimal.class)
          .setParameter("i", p.invoice).setParameter("id", self).getSingleResult();
      BigDecimal allowed = p.invoice.amount.subtract(p.invoice.tdsAmount).subtract(others);
      if (p.amount.compareTo(allowed) > 0) throw bad("Amount is more than the balance due. Overpayments are not allowed.");
      if (!p.reference.isEmpty()) {
        if (count("from Payment x where x.invoice = ?1 and lower(x.reference) = lower(?2) and x.id <> ?3", p.invoice, p.reference, self) > 0)
          throw bad("A payment with this reference is already recorded for this invoice.");
      } else if (count("from Payment x where x.invoice = ?1 and x.amount = ?2 and x.paidOn = ?3 and x.method = ?4 and x.reference = '' and x.id <> ?5",
          p.invoice, p.amount, p.paidOn, p.method, self) > 0)
        throw bad("An identical payment is already recorded. Add a reference if it is genuine.");
    }
  }
  public void refresh(Invoice i) {
    if (i.status.equals("Draft") || i.status.equals("Cancelled")) return;
    BigDecimal paid = paid(i);
    i.status = paid.compareTo(i.amount.subtract(i.tdsAmount)) >= 0 ? "Paid" : paid.signum() > 0 ? "Part Paid" : "Issued";
  }
}
