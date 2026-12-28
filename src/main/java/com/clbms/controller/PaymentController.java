package com.clbms.controller;
import com.clbms.service.*;
import java.math.BigDecimal;
import java.security.Principal;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
@RestController
public class PaymentController {
  private final PaymentService payments; private final PermissionService perms;
  PaymentController(PaymentService p, PermissionService s) { payments = p; perms = s; }
  record PaymentIn(BigDecimal amount, String method) {}
  @PostMapping("/api/invoices/{id}/payments")
  Map<String, String> pay(@PathVariable Long id, @RequestBody PaymentIn in, Principal me) {
    var user = perms.require(me.getName(), "payment", "add");
    return Map.of("status", payments.pay(id, in.amount(), in.method(), user));
  }
}
