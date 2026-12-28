
package com.clbms.service;


import com.clbms.entity.Invoice;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

@Service
public class InvoicePdfService {

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd MMM yyyy");

    private static final NumberFormat CURRENCY =
            NumberFormat.getCurrencyInstance(new Locale("en", "IN"));

    public byte[] generate(Invoice invoice) {

        try (PDDocument document = new PDDocument();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {

            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);

            try (PDPageContentStream stream =
                         new PDPageContentStream(document, page)) {

                float left = 55;
                float y = 785;

                // Company heading
                write(stream, new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD),
                        22, left, y, "CEREBRAL LAB");

                y -= 22;

                write(stream, new PDType1Font(Standard14Fonts.FontName.HELVETICA),
                        10, left, y, "BUSINESS MANAGEMENT");

                // Invoice heading
                y -= 55;

                write(stream, new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD),
                        24, left, y, "INVOICE");

                y -= 35;

                line(stream, left, y, 540, y);

                // Invoice details
                y -= 30;
                write(stream, new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD),
                        11, left, y, "Invoice Number:");

                write(stream, new PDType1Font(Standard14Fonts.FontName.HELVETICA),
                        11, 180, y, safe(invoice.number));

                y -= 22;
                write(stream, new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD),
                        11, left, y, "Issue Date:");

                write(stream, new PDType1Font(Standard14Fonts.FontName.HELVETICA),
                        11, 180, y,
                        invoice.issueDate == null ? "-" :
                                invoice.issueDate.format(DATE_FORMAT));

                y -= 22;
                write(stream, new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD),
                        11, left, y, "Due Date:");

                write(stream, new PDType1Font(Standard14Fonts.FontName.HELVETICA),
                        11, 180, y,
                        invoice.dueDate == null ? "-" :
                                invoice.dueDate.format(DATE_FORMAT));

                y -= 22;
                write(stream, new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD),
                        11, left, y, "Status:");

                write(stream, new PDType1Font(Standard14Fonts.FontName.HELVETICA),
                        11, 180, y, safe(invoice.status));

                // Customer details
                y -= 45;

                write(stream, new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD),
                        13, left, y, "BILL TO");

                y -= 25;

                write(stream, new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD),
                        12, left, y,
                        invoice.company == null ? "-" :
                                safe(invoice.company.name));

                y -= 20;

                if (invoice.company != null) {
                    write(stream, new PDType1Font(Standard14Fonts.FontName.HELVETICA),
                            10, left, y,
                            safe(invoice.company.address));

                    y -= 18;

                    write(stream, new PDType1Font(Standard14Fonts.FontName.HELVETICA),
                            10, left, y,
                            safe(invoice.company.city));
                }

                // Description
                y -= 55;

                line(stream, left, y, 540, y);
                y -= 25;

                write(stream, new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD),
                        11, left, y, "DESCRIPTION");

                y -= 25;

                write(stream, new PDType1Font(Standard14Fonts.FontName.HELVETICA),
                        11, left, y, safe(invoice.description));

                // Amount section
                y -= 55;

                line(stream, left, y, 540, y);
                y -= 30;

                BigDecimal amount = invoice.amount == null
                        ? BigDecimal.ZERO : invoice.amount;

                BigDecimal tds = invoice.tdsAmount == null
                        ? BigDecimal.ZERO : invoice.tdsAmount;

                BigDecimal net = amount.subtract(tds);

                write(stream, new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD),
                        11, 350, y, "Invoice Amount:");

                write(stream, new PDType1Font(Standard14Fonts.FontName.HELVETICA),
                        11, 460, y, currency(amount));

                y -= 25;

                write(stream, new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD),
                        11, 350, y, "TDS Amount:");

                write(stream, new PDType1Font(Standard14Fonts.FontName.HELVETICA),
                        11, 460, y, currency(tds));

                y -= 30;

                line(stream, 345, y, 540, y);
                y -= 28;

                write(stream, new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD),
                        14, 350, y, "NET PAYABLE:");

                write(stream, new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD),
                        14, 460, y, currency(net));

                // Footer
                y = 75;

                write(stream, new PDType1Font(Standard14Fonts.FontName.HELVETICA),
                        9, left, y,
                        "Thank you for your business.");

                write(stream, new PDType1Font(Standard14Fonts.FontName.HELVETICA),
                        8, left, y - 15,
                        "Generated by Cerebral Lab Business Management System.");

            }

            document.save(output);
            return output.toByteArray();

        } catch (IOException e) {
            throw new IllegalStateException(
                    "Unable to generate invoice PDF", e);
        }
    }

    private void write(PDPageContentStream stream,
                       org.apache.pdfbox.pdmodel.font.PDFont font,
                       float size, float x, float y, String value)
            throws IOException {

        stream.beginText();
        stream.setFont(font, size);
        stream.newLineAtOffset(x, y);
        stream.showText(safe(value));
        stream.endText();
    }

    private void line(PDPageContentStream stream,
                      float x1, float y1, float x2, float y2)
            throws IOException {

        stream.moveTo(x1, y1);
        stream.lineTo(x2, y2);
        stream.stroke();
    }

    private String currency(BigDecimal amount) {
        return CURRENCY.format(amount);
    }

    private String safe(String value) {
        if (value == null || value.isBlank()) {
            return "-";
        }

        // Standard PDF fonts support only a limited character set.
        return value.replaceAll("[^\\x20-\\x7E]", " ");
    }
}
