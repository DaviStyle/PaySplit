package com.paysplit.transaction;

import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.paysplit.common.MoneyFormat;
import com.paysplit.user.User;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Renders receipts (PDF) and statements (CSV or PDF). Amounts are formatted only here, for humans. */
@Component
public class DocumentRenderer {

    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public byte[] receiptPdf(User user, Transaction t) {
        ZoneId zone = ZoneId.of(user.getTimezone());
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A5);
        PdfWriter.getInstance(doc, out);
        doc.open();
        doc.add(new Paragraph("PaySplit receipt", FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16)));
        doc.add(new Paragraph(" "));
        PdfPTable table = new PdfPTable(2);
        table.setWidthPercentage(100);
        row(table, "Reference", t.getReference());
        row(table, "Type", t.getType().name().replace('_', ' '));
        row(table, "Amount", MoneyFormat.format(t.getAmount(), t.getCurrency()));
        row(table, "Status", t.getStatus().name());
        row(table, "Description", t.getDescription());
        if (t.getCounterparty() != null) row(table, "Counterparty", t.getCounterparty());
        row(table, "Account holder", user.getFullName());
        row(table, "Date", TS.format(t.getCreatedAt().atZone(zone)) + " (" + zone + ")");
        row(table, "Last updated", TS.format(t.getUpdatedAt().atZone(zone)));
        doc.add(table);
        doc.add(new Paragraph(" "));
        doc.add(new Paragraph("Sandbox environment: no real money moved.", FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 8)));
        doc.close();
        return out.toByteArray();
    }

    public byte[] statementCsv(List<Transaction> rows, ZoneId zone) {
        StringBuilder sb = new StringBuilder("date,reference,type,direction,description,counterparty,amount_minor,currency,status\n");
        for (Transaction t : rows) {
            sb.append(TS.format(t.getCreatedAt().atZone(zone))).append(',')
                    .append(csv(t.getReference())).append(',')
                    .append(t.getType()).append(',')
                    .append(t.getDirection()).append(',')
                    .append(csv(t.getDescription())).append(',')
                    .append(csv(t.getCounterparty())).append(',')
                    .append(t.getAmount()).append(',')
                    .append(t.getCurrency()).append(',')
                    .append(t.getStatus()).append('\n');
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    public byte[] statementPdf(User user, List<Transaction> rows, Instant from, Instant to, long salaryBalance,
                               long walletsBalance) {
        ZoneId zone = ZoneId.of(user.getTimezone());
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4.rotate());
        PdfWriter.getInstance(doc, out);
        doc.open();
        doc.add(new Paragraph("PaySplit account statement", FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16)));
        doc.add(new Paragraph(user.getFullName() + "  |  " + TS.format(from.atZone(zone)) + " to " + TS.format(to.atZone(zone))));
        doc.add(new Paragraph("Current salary account balance: " + MoneyFormat.format(salaryBalance, user.getCurrency())
                + "   Wallets: " + MoneyFormat.format(walletsBalance, user.getCurrency())));
        doc.add(new Paragraph(" "));
        PdfPTable table = new PdfPTable(new float[]{2.2f, 3.2f, 2.4f, 4f, 2.2f, 1.6f});
        table.setWidthPercentage(100);
        for (String h : List.of("Date", "Reference", "Type", "Description", "Amount", "Status")) {
            table.addCell(new Phrase(h, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9)));
        }
        Font f = FontFactory.getFont(FontFactory.HELVETICA, 8);
        for (Transaction t : rows) {
            table.addCell(new Phrase(TS.format(t.getCreatedAt().atZone(zone)), f));
            table.addCell(new Phrase(t.getReference(), f));
            table.addCell(new Phrase(t.getType().name(), f));
            table.addCell(new Phrase(t.getDescription(), f));
            table.addCell(new Phrase((t.getDirection() == Direction.OUT ? "-" : "") + MoneyFormat.format(t.getAmount(), t.getCurrency()), f));
            table.addCell(new Phrase(t.getStatus().name(), f));
        }
        doc.add(table);
        doc.close();
        return out.toByteArray();
    }

    private static void row(PdfPTable t, String k, String v) {
        t.addCell(new Phrase(k, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9)));
        t.addCell(new Phrase(v == null ? "" : v, FontFactory.getFont(FontFactory.HELVETICA, 9)));
    }

    /** Quotes CSV fields and neutralises spreadsheet formula injection (=, +, -, @ at the start). */
    static String csv(String v) {
        if (v == null) return "";
        String s = v;
        if (!s.isEmpty() && "=+-@".indexOf(s.charAt(0)) >= 0) s = "'" + s;
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }
}
