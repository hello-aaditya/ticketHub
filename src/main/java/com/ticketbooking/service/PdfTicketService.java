package com.ticketbooking.service;

import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.lowagie.text.pdf.draw.LineSeparator;
import com.ticketbooking.entity.Booking;
import com.ticketbooking.entity.Seat;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
public class PdfTicketService {

    public byte[] generateTicketPdf(List<Booking> bookings) {
        if (bookings == null || bookings.isEmpty()) {
            throw new IllegalArgumentException("No bookings provided for ticket generation");
        }

        // All bookings in a transaction will belong to the same show, event, and user.
        Booking firstBooking = bookings.get(0);
        String eventName = firstBooking.getShow().getEvent().getName();
        String venue = firstBooking.getShow().getEvent().getVenue();
        String showTime = firstBooking.getShow().getShowTime()
                .format(DateTimeFormatter.ofPattern("MMM dd, yyyy 'at' HH:mm"));
        String ticketRef = firstBooking.getBookingRef();
        String userName = firstBooking.getUser().getUsername();

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.A4, 50, 50, 50, 50);
            PdfWriter.getInstance(document, baos);
            document.open();

            // Fonts
            Font headerFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18);
            Font normalFont = FontFactory.getFont(FontFactory.HELVETICA, 12);
            Font boldFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12);

            // Greeting
            document.add(new Paragraph("Hi " + userName + ",", normalFont));
            document.add(new Paragraph(" "));
            document.add(new Paragraph("Congratulations! Your tickets have been successfully booked.", normalFont));
            document.add(new Paragraph(
                    "Please find your ticket details below. This document serves as your official entry pass.",
                    normalFont));
            document.add(new Paragraph(" "));

            // Ticket Header
            LineSeparator ls = new LineSeparator();
            document.add(new Chunk(ls));
            document.add(new Paragraph(" "));

            Paragraph ticketHeader = new Paragraph("EVENT TICKET", headerFont);
            ticketHeader.setAlignment(Element.ALIGN_CENTER);
            document.add(ticketHeader);

            document.add(new Paragraph(" "));
            document.add(new Chunk(ls));
            document.add(new Paragraph(" "));

            // Ticket Details Table
            PdfPTable infoTable = new PdfPTable(2);
            infoTable.setWidthPercentage(100);
            infoTable.setWidths(new float[] { 0.3f, 0.7f });

            addTableRow(infoTable, "Ticket Ref :", ticketRef, boldFont, normalFont);
            addTableRow(infoTable, "Event :", eventName, boldFont, normalFont);
            addTableRow(infoTable, "Venue :", venue, boldFont, normalFont);
            addTableRow(infoTable, "Show Time :", showTime, boldFont, normalFont);

            document.add(infoTable);
            document.add(new Paragraph(" "));

            // Seat Details Table
            document.add(new Paragraph("Seat Details:", boldFont));

            PdfPTable seatTable = new PdfPTable(2);
            seatTable.setWidthPercentage(100);
            seatTable.setWidths(new float[] { 0.7f, 0.3f });

            double totalAmount = 0;
            double pricePerTicket = firstBooking.getShow().getTicketPrice();

            for (Booking booking : bookings) {
                Seat seat = booking.getSeat();
                String seatDesc = seat.getSeatNumber() + " (" + seat.getCategory() + ")";

                PdfPCell seatCell = new PdfPCell(new Phrase("  " + seatDesc, normalFont));
                seatCell.setBorder(Rectangle.NO_BORDER);
                seatTable.addCell(seatCell);

                PdfPCell priceCell = new PdfPCell(new Phrase("₹ " + String.format("%.2f", pricePerTicket), normalFont));
                priceCell.setBorder(Rectangle.NO_BORDER);
                seatTable.addCell(priceCell);

                totalAmount += pricePerTicket;
            }

            document.add(seatTable);
            document.add(new Paragraph(" "));
            document.add(new Chunk(ls));
            document.add(new Paragraph(" "));

            // Total & Status
            PdfPTable totalTable = new PdfPTable(2);
            totalTable.setWidthPercentage(100);
            totalTable.setWidths(new float[] { 0.7f, 0.3f });

            addTableRow(totalTable, "Total Amount :", "₹ " + String.format("%.2f", totalAmount), boldFont, boldFont);
            document.add(totalTable);

            document.add(new Paragraph(" "));

            PdfPTable statusTable = new PdfPTable(2);
            statusTable.setWidthPercentage(100);
            statusTable.setWidths(new float[] { 0.3f, 0.7f });
            addTableRow(statusTable, "Status :", "CONFIRMED", boldFont, boldFont);
            document.add(statusTable);

            document.add(new Paragraph(" "));
            document.add(new Chunk(ls));
            document.add(new Paragraph(" "));

            // Footer
            document.add(new Paragraph("Thank you for choosing TicketHub!", normalFont));

            document.close();
            return baos.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate ticket PDF", e);
        }
    }

    private void addTableRow(PdfPTable table, String label, String value, Font labelFont, Font valueFont) {
        PdfPCell labelCell = new PdfPCell(new Phrase(label, labelFont));
        labelCell.setBorder(Rectangle.NO_BORDER);
        table.addCell(labelCell);

        PdfPCell valueCell = new PdfPCell(new Phrase(value, valueFont));
        valueCell.setBorder(Rectangle.NO_BORDER);
        table.addCell(valueCell);
    }
}
