package com.clbms.service;
import com.clbms.entity.*;
import com.clbms.repository.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
@Service
public class PaymentService {
  private final InvoiceRepository invoices; private final PaymentRepository payments;
  PaymentService(InvoiceRepository i, PaymentRepository p) { invoices = i; payments = p; }
  @Transactional
  public String pay(Long invoiceId, BigDecimal amount, String method, User by) {
    Invoice inv = invoices.lockById(invoiceId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    if (amount == null || amount.signum() <= 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Amount must be positive");
    Payment p = new Payment();
    p.invoice = inv; p.amount = amount; p.createdBy = by;
    if (method != null) p.method = method;
    payments.save(p);
    if (!inv.status.equals("Draft") && !inv.status.equals("Cancelled")) {
      BigDecimal paid = payments.totalPaid(inv);
      inv.status = paid.compareTo(inv.amount.subtract(inv.tdsAmount)) >= 0 ? "Paid" : paid.signum() > 0 ? "Part Paid" : "Issued";
    }
    return inv.status;
  }
}
