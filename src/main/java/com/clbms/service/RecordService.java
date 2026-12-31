package com.clbms.service;
import com.clbms.entity.*;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.beans.DirectFieldAccessor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** Contacts, follow-ups and trainings. */
@Service @Transactional
public class RecordService {
  public record Field(String name, String label, String type, boolean required, String value, Map<String, String> options) {}
  public record Row(Long id, List<String> cells) {}
  public record Module(String title, String permission, Class<? extends Base> type, List<String> spec, List<String> columns) {}
  /* spec: name|label|type|required|choices */
  public static final Map<String, Module> MODULES = Map.of(
    "quotations", new Module("Quotations", "quotation", Quotation.class, List.of(
        "company|Company|company|y", "title|Title|text|y", "amount|Amount|number|y", "validUntil|Valid until|date|n",
        "status|Status|select|y|Draft,Sent,Accepted,Rejected,Expired", "notes|Notes|text|n"),
        List.of("reference", "company", "title", "amount", "status")),
    "invoices", new Module("Invoices", "invoice", Invoice.class, List.of(
        "company|Company|company|y", "quotation|Quotation|quotation|n", "description|Description|text|y",
        "issueDate|Issue date|date|y", "dueDate|Due date|date|y", "amount|Amount|number|y", "tdsAmount|TDS amount|number|n",
        "status|Status|select|y|Draft,Issued,Cancelled", "recipientEmail|Recipient email|email|n"),
        List.of("number", "company", "dueDate", "amount", "status")),
    "payments", new Module("Payments", "payment", Payment.class, List.of(
        "invoice|Invoice|invoice|y", "amount|Amount|number|y", "paidOn|Paid on|date|y",
        "method|Method|select|y|Bank Transfer,UPI,Cheque,Cash,Card,Other", "methodOther|Other method|text|n",
        "reference|Reference|text|n", "notes|Notes|text|n"),
        List.of("paidOn", "invoice", "amount", "method", "reference")),
          "contacts", new Module("Contacts", "contact", Contact.class, List.of(
                  "company|Company|company|y",
                  "name|Contact Person|text|y",
                  "designation|Designation|text|n",
                  "phone|Phone|text|n",
                  "email|Email|email|n",
                  "isPrimary|Primary Contact|select|y|false,true"),
                  List.of("company", "name", "designation", "phone", "email", "isPrimary")),
    "followups", new Module("Follow-ups", "followup", FollowUp.class, List.of(
        "company|Company|company|y", "contact|Contact|contact|n", "dueAt|Due at|datetime-local|y",
        "channel|Channel|select|y|Call,Email,WhatsApp,Meeting,Reference,Other", "channelOther|Other channel|text|n",
        "status|Status|select|y|Pending,Completed,Cancelled", "notes|Notes|text|n", "outcome|Outcome|text|n"),
        List.of("company", "dueAt", "channel", "status")),
    "trainings", new Module("Trainings", "training", TrainingProgram.class, List.of(
        "company|Company|company|y", "title|Title|text|y",
        "trainingType|Type|select|y|Soft Skills,Employability,Sales,Leadership,Communication,AI,Other",
        "trainingTypeOther|Other type|text|n", "startDate|Start date|date|y", "endDate|End date|date|y",
        "location|Location|text|n", "trainer|Trainer|text|n", "participants|Participants|number|y",
        "fee|Fee|number|y", "expense|Expense|number|y",
        "status|Status|select|y|Planned,Confirmed,Completed,Cancelled", "feedback|Feedback|text|n"),
        List.of("company", "title", "startDate", "status")));

  private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");
  private final EntityManager em;
  private final FinanceRules finance;
  RecordService(EntityManager em, FinanceRules finance) { this.em = em; this.finance = finance; }

  public Base get(Module m, Long id) {
    Base b = id == null ? null : em.find(m.type(), id);
    if (b == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    return b;
  }
  public List<Row> rows(Module m) {
    return em.createQuery("from " + m.type().getSimpleName() + " x order by x.id desc", m.type()).getResultList().stream()
        .map(b -> {
          var a = new DirectFieldAccessor(b);
          return new Row(b.id, m.columns().stream().map(c -> show(a.getPropertyValue(c)).replace('T', ' ')).toList());
        }).toList();
  }
  public List<Field> fields(Module m, Long id) {
    var a = new DirectFieldAccessor(id == null ? blank(m) : get(m, id));
    return m.spec().stream().map(s -> {
      String[] p = s.split("\\|");
      Map<String, String> options = new LinkedHashMap<>();
      if (p[2].equals("company"))
        em.createQuery("from Company c order by c.name", Company.class).getResultList().forEach(c -> options.put("" + c.id, c.name));
      if (p[2].equals("contact"))
        em.createQuery("from Contact c order by c.name", Contact.class).getResultList().forEach(c -> options.put("" + c.id, c.name + " (" + c.company.name + ")"));
      if (p[2].equals("quotation"))
        em.createQuery("from Quotation q order by q.id desc", Quotation.class).getResultList().forEach(q -> options.put("" + q.id, q.reference + " - " + q.company.name + " - " + q.amount));
      if (p[2].equals("invoice"))
        em.createQuery("from Invoice i order by i.id desc", Invoice.class).getResultList().forEach(i -> options.put("" + i.id, i.number + " - " + i.company.name));
      if (p.length > 4) for (String o : p[4].split(",")) options.put(o, o);
      Object v = a.getPropertyValue(p[0]);
      String value = v instanceof Base ref ? "" + ref.id : show(v);
      if (m.type() == Invoice.class && p[0].equals("status") && !options.containsKey(value)) value = "Issued";
      boolean select = List.of("company", "contact", "quotation", "invoice", "select").contains(p[2]);
      return new Field(p[0], p[1], select ? "select" : p[2],
          p[3].equals("y"), value, options);
    }).toList();
  }
  private Base blank(Module m) {
    try { return m.type().getDeclaredConstructor().newInstance(); }
    catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
  }
  private String show(Object v) {
    if (v == null) return "";
    if (v instanceof Company c) return c.name;
    if (v instanceof Quotation q) return q.reference;
    if (v instanceof Invoice i) return i.number;
    if (v instanceof Instant i) return LocalDateTime.ofInstant(i, ZONE).truncatedTo(ChronoUnit.MINUTES).toString();
    return v.toString();
  }
  public void save(Module m, Long id, Map<String, String> form) {
    Base b = id == null ? blank(m) : get(m, id);
    var a = new DirectFieldAccessor(b);
    Map<String, Object> old = new HashMap<>();
    for (String s : m.spec()) { String n = s.split("\\|")[0]; old.put(n, a.getPropertyValue(n)); }
    Invoice previous = b instanceof Payment x ? x.invoice : null;
    try {
      for (String s : m.spec()) {
        String[] p = s.split("\\|");
        String v = form.getOrDefault(p[0], "").strip();
        if (v.isEmpty() && p[3].equals("y")) throw bad(p[1] + " is required");
        Class<?> t = a.getPropertyType(p[0]);
        Object value = t == String.class ? v : v.isEmpty() ? null
            : Base.class.isAssignableFrom(t) ? em.find(t, Long.valueOf(v))
            : t == LocalDate.class ? LocalDate.parse(v)
            : t == Instant.class ? LocalDateTime.parse(v).atZone(ZONE).toInstant()
            : t == BigDecimal.class ? new BigDecimal(v)
            : t == int.class ? Integer.parseInt(v) : Boolean.parseBoolean(v);
        if ((value instanceof BigDecimal d && d.signum() < 0) || (value instanceof Integer n && n < 0))
          throw bad(p[1] + " cannot be negative");
        a.setPropertyValue(p[0], value);
      }
    } catch (IllegalArgumentException | java.time.DateTimeException e) { throw bad("Invalid value"); }
    if (b instanceof TrainingProgram t && t.endDate.isBefore(t.startDate)) throw bad("End date is before start date");
    if (b instanceof FollowUp f && f.contact != null && !f.contact.company.id.equals(f.company.id))
      throw bad("Contact belongs to another company");
    finance.check(b, old);

    if (id == null) {

      Authentication auth =
              SecurityContextHolder.getContext().getAuthentication();

      if (auth != null && auth.isAuthenticated()
              && !"anonymousUser".equals(auth.getPrincipal())) {

        String username = auth.getName();

        if (b instanceof Invoice invoice) {
          invoice.createdByUsername = username;
        }

        if (b instanceof Payment payment) {
          payment.createdBy = em.createQuery(
                          "from User u where u.username = :username", User.class)
                  .setParameter("username", username)
                  .getSingleResult();
        }
      }

      em.persist(b);
    }
    if (b instanceof Payment x) {
      finance.refresh(x.invoice);
      if (previous != null && previous != x.invoice) finance.refresh(previous);
    }
  }
  public void delete(Module m, Long id) {
    Base b = get(m, id);
    if (b instanceof Contact c)
      em.createQuery("update FollowUp f set f.contact = null where f.contact = :c").setParameter("c", c).executeUpdate();
    if (b instanceof Quotation q && used("from Invoice x where x.quotation = :v", q))
      throw bad("Cannot delete: invoices were created from this quotation.");
    if (b instanceof Invoice i && used("from Payment x where x.invoice = :v", i))
      throw bad("Cannot delete: this invoice has payments.");
    em.remove(b);
    if (b instanceof Payment x) finance.refresh(x.invoice);
  }
  private boolean used(String from, Object v) {
    return em.createQuery("select count(x) " + from, Long.class).setParameter("v", v).getSingleResult() > 0;
  }
  private ResponseStatusException bad(String msg) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, msg); }
}
