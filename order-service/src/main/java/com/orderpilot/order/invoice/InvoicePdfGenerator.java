package com.orderpilot.order.invoice;

import com.orderpilot.order.domain.Order;
import com.orderpilot.order.domain.OrderItem;
import org.openpdf.text.Document;
import org.openpdf.text.DocumentException;
import org.openpdf.text.Font;
import org.openpdf.text.Paragraph;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfWriter;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.format.DateTimeFormatter;

@Component
public class InvoicePdfGenerator {

    private static final Font TITLE_FONT = new Font(Font.HELVETICA, 18, Font.BOLD);
    private static final Font HEADING_FONT = new Font(Font.HELVETICA, 11, Font.BOLD);
    private static final Font BODY_FONT = new Font(Font.HELVETICA, 10, Font.NORMAL);

    public byte[] generate(Order order) {
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Document document = new Document();
            PdfWriter.getInstance(document, output);
            document.open();

            document.add(new Paragraph("OrderPilot Invoice", TITLE_FONT));
            document.add(new Paragraph("Order ID: " + order.getId(), BODY_FONT));
            document.add(new Paragraph("Customer ID: " + order.getUserId(), BODY_FONT));
            document.add(new Paragraph("Order date: " + DateTimeFormatter.ISO_INSTANT.format(order.getCreatedAt()), BODY_FONT));
            document.add(new Paragraph("Status: " + order.getStatus(), BODY_FONT));
            document.add(new Paragraph(" "));

            PdfPTable table = new PdfPTable(new float[]{4f, 1f, 2f, 2f});
            table.setWidthPercentage(100);
            addCell(table, "Item", HEADING_FONT);
            addCell(table, "Qty", HEADING_FONT);
            addCell(table, "Unit Price", HEADING_FONT);
            addCell(table, "Line Total", HEADING_FONT);
            for (OrderItem item : order.getItems()) {
                addCell(table, item.getProductName(), BODY_FONT);
                addCell(table, String.valueOf(item.getQuantity()), BODY_FONT);
                addCell(table, item.getUnitPrice().toPlainString(), BODY_FONT);
                addCell(table, item.getLineTotal().toPlainString(), BODY_FONT);
            }
            document.add(table);
            document.add(new Paragraph(" "));
            document.add(new Paragraph("Total: " + order.getTotalAmount().toPlainString() + " " + order.getCurrency(), HEADING_FONT));
            document.close();
            return output.toByteArray();
        } catch (DocumentException | IOException ex) {
            throw new IllegalStateException("Failed to generate invoice PDF for order " + order.getId(), ex);
        }
    }

    private void addCell(PdfPTable table, String text, Font font) {
        table.addCell(new PdfPCell(new Paragraph(text, font)));
    }
}