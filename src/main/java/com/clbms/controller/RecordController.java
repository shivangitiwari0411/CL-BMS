package com.clbms.controller;
import com.clbms.service.*;
import java.security.Principal;
import java.util.Map;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import com.clbms.entity.Invoice;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
@Controller @RequestMapping("/{key:contacts|followups|trainings|quotations|invoices|payments}")
public class RecordController {
  private final RecordService records;
  private final PermissionService perms;
  private final InvoicePdfService invoicePdf;

  RecordController(RecordService r, PermissionService p,
                   InvoicePdfService invoicePdf) {
    records = r;
    perms = p;
    this.invoicePdf = invoicePdf;
  }

  private RecordService.Module check(String key, String action, Principal me, Model model) {
    var m = RecordService.MODULES.get(key);
    perms.require(me.getName(), m.permission(), action);
    if (model != null) {
      model.addAttribute("key", key);
      model.addAttribute("title", m.title());
    }
    return m;
  }

  @GetMapping
  String list(@PathVariable String key, Principal me, Model model) {
    var m = check(key, "view", me, model);
    model.addAttribute("columns", m.columns());
    model.addAttribute("rows", records.rows(m));
    return "records/list";
  }

  @GetMapping({"/new", "/{id}/edit"})
  String form(@PathVariable String key, @PathVariable(required = false) Long id, Principal me, Model model) {
    var m = check(key, id == null ? "add" : "edit", me, model);
    model.addAttribute("id", id);
    model.addAttribute("fields", records.fields(m, id));
    return "records/form";
  }

  @PostMapping("/save")
  String save(@PathVariable String key, @RequestParam(required = false) Long id,
              @RequestParam Map<String, String> data, Principal me, RedirectAttributes ra) {
    var m = check(key, id == null ? "add" : "edit", me, null);
    try {
      records.save(m, id, data);
      ra.addFlashAttribute("msg", "Saved.");
    } catch (ResponseStatusException e) {
      ra.addFlashAttribute("msg", e.getReason());
      return "redirect:/" + key + (id == null ? "/new" : "/" + id + "/edit");
    }
    return "redirect:/" + key;
  }

  @PostMapping("/{id}/delete")
  String delete(@PathVariable String key, @PathVariable Long id, Principal me, RedirectAttributes ra) {
    var m = check(key, "delete", me, null);
    try {
      records.delete(m, id);
      ra.addFlashAttribute("msg", "Deleted.");
    } catch (ResponseStatusException e) {
      ra.addFlashAttribute("msg", e.getReason());
    }
    return "redirect:/" + key;
  }
  @GetMapping("/{id}/download")
  ResponseEntity<byte[]> downloadInvoice(
          @PathVariable String key,
          @PathVariable Long id,
          Principal me) {

    if (!"invoices".equals(key)) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    perms.require(me.getName(), "invoice", "view");

    Invoice invoice = (Invoice) records.get(
            RecordService.MODULES.get("invoices"), id);

    byte[] pdf = invoicePdf.generate(invoice);

    String filename = "Invoice-" + invoice.number + ".pdf";

    return ResponseEntity.ok()
            .contentType(MediaType.APPLICATION_PDF)
            .header(HttpHeaders.CONTENT_DISPOSITION,
                    "attachment; filename=\"" + filename + "\"")
            .body(pdf);
  }
}
