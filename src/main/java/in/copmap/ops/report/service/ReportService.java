package in.copmap.ops.report.service;

import com.itextpdf.io.font.constants.StandardFonts;
import com.itextpdf.kernel.colors.ColorConstants;
import com.itextpdf.kernel.colors.DeviceRgb;
import com.itextpdf.kernel.font.PdfFontFactory;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.element.*;
import com.itextpdf.layout.properties.TextAlignment;
import com.itextpdf.layout.properties.UnitValue;
import in.copmap.ops.alert.repository.AlertRepository;
import in.copmap.ops.assignment.domain.Assignment;
import in.copmap.ops.assignment.repository.AssignmentRepository;
import in.copmap.ops.operation.domain.Operation;
import in.copmap.ops.operation.repository.OperationRepository;
import in.copmap.ops.patrol.domain.Patrol;
import in.copmap.ops.patrol.repository.PatrolRepository;
import in.copmap.ops.tracking.repository.PatrolLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

/**
 * PDF Report generation using iText 8.
 *
 * Two report types:
 *   - Patrol Summary Report
 *   - Operation (Bandobast/Nakabandi) Summary Report
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportService {

    private static final DateTimeFormatter FMT =
        DateTimeFormatter.ofPattern("dd-MMM-yyyy HH:mm 'IST'").withZone(ZoneOffset.ofHoursMinutes(5, 30));

    private static final DeviceRgb HEADER_COLOR = new DeviceRgb(0x1a, 0x56, 0x7e);  // CopMap blue
    private static final DeviceRgb ACCENT_COLOR = new DeviceRgb(0xe8, 0x4a, 0x4a);  // alert red

    private final PatrolRepository     patrolRepository;
    private final AssignmentRepository assignmentRepository;
    private final PatrolLogRepository  patrolLogRepository;
    private final OperationRepository  operationRepository;
    private final AlertRepository      alertRepository;

    // ── Patrol PDF ──────────────────────────────────────────────

    public byte[] generatePatrolReport(UUID patrolId) {
        Patrol patrol = patrolRepository.findById(patrolId)
                .orElseThrow(() -> new NoSuchElementException("Patrol not found"));

        List<Assignment> assignments = assignmentRepository.findByPatrol_Id(patrolId);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (PdfDocument pdf = new PdfDocument(new PdfWriter(baos));
             Document doc = new Document(pdf)) {

            var bold   = PdfFontFactory.createFont(StandardFonts.HELVETICA_BOLD);
            var normal = PdfFontFactory.createFont(StandardFonts.HELVETICA);

            // ── Header ────────────────────────────────────────
            addHeader(doc, bold, "PATROL OPERATION REPORT", "CopMap Operations System");

            // ── Patrol Details ────────────────────────────────
            addSectionTitle(doc, bold, "Patrol Details");
            Table details = new Table(UnitValue.createPercentArray(new float[]{2, 3}))
                    .setWidth(UnitValue.createPercentValue(100));

            addRow(details, "Patrol ID",      patrol.getId().toString(), normal);
            addRow(details, "Title",          patrol.getTitle(), normal);
            addRow(details, "Beat",           patrol.getBeatName() != null ? patrol.getBeatName() : "—", normal);
            addRow(details, "Station",        patrol.getStation().getName(), normal);
            addRow(details, "Planned By",     patrol.getPlannedBy().getFullName() + " (" + patrol.getPlannedBy().getBadgeNo() + ")", normal);
            addRow(details, "Start Time",     FMT.format(patrol.getStartTime()), normal);
            addRow(details, "End Time",       FMT.format(patrol.getEndTime()), normal);
            addRow(details, "Status",         patrol.getStatus().name(), normal);
            doc.add(details);

            // ── Waypoints ─────────────────────────────────────
            addSectionTitle(doc, bold, "Waypoints (" + patrol.getWaypoints().size() + ")");
            if (!patrol.getWaypoints().isEmpty()) {
                Table wpTable = new Table(UnitValue.createPercentArray(new float[]{1, 2, 2, 2, 2}))
                        .setWidth(UnitValue.createPercentValue(100));
                addTableHeader(wpTable, bold, "#", "Name", "Lat", "Lng", "Radius (m)");
                patrol.getWaypoints().forEach(wp -> {
                    wpTable.addCell(new Cell().add(new Paragraph(String.valueOf(wp.getSeqNo())).setFont(normal)));
                    wpTable.addCell(new Cell().add(new Paragraph(wp.getName()).setFont(normal)));
                    wpTable.addCell(new Cell().add(new Paragraph(wp.getLat().toPlainString()).setFont(normal)));
                    wpTable.addCell(new Cell().add(new Paragraph(wp.getLng().toPlainString()).setFont(normal)));
                    wpTable.addCell(new Cell().add(new Paragraph(String.valueOf(wp.getRadiusM())).setFont(normal)));
                });
                doc.add(wpTable);
            }

            // ── Officer Assignments ───────────────────────────
            addSectionTitle(doc, bold, "Officer Assignments (" + assignments.size() + ")");
            if (!assignments.isEmpty()) {
                Table aTable = new Table(UnitValue.createPercentArray(new float[]{2, 2, 2, 2, 2}))
                        .setWidth(UnitValue.createPercentValue(100));
                addTableHeader(aTable, bold, "Badge No", "Officer Name", "Status", "Checked In", "Checked Out");

                assignments.forEach(a -> {
                    aTable.addCell(cell(a.getOfficer().getBadgeNo(), normal));
                    aTable.addCell(cell(a.getOfficer().getFullName(), normal));
                    aTable.addCell(cell(a.getStatus().name(), normal));
                    aTable.addCell(cell(a.getCheckedInAt() != null ? FMT.format(a.getCheckedInAt()) : "—", normal));
                    aTable.addCell(cell(a.getCheckedOutAt() != null ? FMT.format(a.getCheckedOutAt()) : "—", normal));
                });
                doc.add(aTable);
            }

            // ── Check-In Logs ─────────────────────────────────
            var logs = patrolLogRepository.findByPatrol_IdOrderByLoggedAtDesc(patrolId);
            addSectionTitle(doc, bold, "Waypoint Check-In Log (" + logs.size() + " entries)");
            if (!logs.isEmpty()) {
                Table logTable = new Table(UnitValue.createPercentArray(new float[]{2, 2, 2, 1, 2}))
                        .setWidth(UnitValue.createPercentValue(100));
                addTableHeader(logTable, bold, "Officer", "Waypoint", "Logged At", "Valid", "Notes");
                logs.forEach(l -> {
                    logTable.addCell(cell(l.getAssignment().getOfficer().getBadgeNo(), normal));
                    logTable.addCell(cell(l.getWaypoint().getName(), normal));
                    logTable.addCell(cell(FMT.format(l.getLoggedAt()), normal));
                    var validCell = new Cell().add(new Paragraph(l.isValid() ? "✓" : "⚠").setFont(bold));
                    if (!l.isValid()) validCell.setFontColor(ACCENT_COLOR);
                    logTable.addCell(validCell);
                    logTable.addCell(cell(l.getNotes() != null ? l.getNotes() : "—", normal));
                });
                doc.add(logTable);
            }

            addFooter(doc, normal);

        } catch (Exception e) {
            log.error("Error generating patrol PDF: {}", e.getMessage(), e);
            throw new RuntimeException("PDF generation failed: " + e.getMessage());
        }

        return baos.toByteArray();
    }

    // ── Operation PDF ───────────────────────────────────────────

    public byte[] generateOperationReport(UUID operationId) {
        Operation op = operationRepository.findById(operationId)
                .orElseThrow(() -> new NoSuchElementException("Operation not found"));

        var alerts = alertRepository.findByOperationIdOrderByRaisedAtDesc(operationId);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (PdfDocument pdf = new PdfDocument(new PdfWriter(baos));
             Document doc = new Document(pdf)) {

            var bold   = PdfFontFactory.createFont(StandardFonts.HELVETICA_BOLD);
            var normal = PdfFontFactory.createFont(StandardFonts.HELVETICA);

            addHeader(doc, bold,
                    op.getType().name() + " OPERATION REPORT",
                    "CopMap Operations System");

            addSectionTitle(doc, bold, "Operation Details");
            Table details = new Table(UnitValue.createPercentArray(new float[]{2, 3}))
                    .setWidth(UnitValue.createPercentValue(100));
            addRow(details, "Operation ID",   op.getId().toString(), normal);
            addRow(details, "Type",           op.getType().name(), normal);
            addRow(details, "Title",          op.getTitle(), normal);
            addRow(details, "Location",       op.getLocationName() != null ? op.getLocationName() : "—", normal);
            addRow(details, "Station",        op.getStation().getName(), normal);
            addRow(details, "Planned By",     op.getPlannedBy().getFullName() + " (" + op.getPlannedBy().getBadgeNo() + ")", normal);
            addRow(details, "Start Time",     FMT.format(op.getStartTime()), normal);
            addRow(details, "End Time",       FMT.format(op.getEndTime()), normal);
            addRow(details, "Status",         op.getStatus().name(), normal);
            doc.add(details);

            // ── Pickets & Officers ────────────────────────────
            addSectionTitle(doc, bold, "Pickets & Assignments");
            op.getPickets().forEach(picket -> {
                doc.add(new Paragraph("📍 " + picket.getName()).setFont(bold).setMarginTop(8));
                List<Assignment> pas = assignmentRepository.findByPicket_Id(picket.getId());
                if (pas.isEmpty()) {
                    doc.add(new Paragraph("  No officers assigned").setFont(normal).setFontColor(ColorConstants.GRAY));
                } else {
                    Table pTable = new Table(UnitValue.createPercentArray(new float[]{2, 2, 2, 2}))
                            .setWidth(UnitValue.createPercentValue(100));
                    addTableHeader(pTable, bold, "Badge No", "Officer Name", "Status", "Checked In");
                    pas.forEach(a -> {
                        pTable.addCell(cell(a.getOfficer().getBadgeNo(), normal));
                        pTable.addCell(cell(a.getOfficer().getFullName(), normal));
                        pTable.addCell(cell(a.getStatus().name(), normal));
                        pTable.addCell(cell(a.getCheckedInAt() != null ? FMT.format(a.getCheckedInAt()) : "—", normal));
                    });
                    doc.add(pTable);
                }
            });

            // ── Alerts ────────────────────────────────────────
            addSectionTitle(doc, bold, "Alerts (" + alerts.size() + ")");
            if (!alerts.isEmpty()) {
                Table aTable = new Table(UnitValue.createPercentArray(new float[]{2, 1, 2, 2, 2}))
                        .setWidth(UnitValue.createPercentValue(100));
                addTableHeader(aTable, bold, "Type", "Severity", "Raised By", "Time", "Status");
                alerts.forEach(a -> {
                    aTable.addCell(cell(a.getType().name(), normal));
                    var sevCell = new Cell().add(new Paragraph(a.getSeverity()).setFont(bold));
                    if ("CRITICAL".equals(a.getSeverity()) || "HIGH".equals(a.getSeverity())) {
                        sevCell.setFontColor(ACCENT_COLOR);
                    }
                    aTable.addCell(sevCell);
                    aTable.addCell(cell(a.getRaisedBy().getBadgeNo(), normal));
                    aTable.addCell(cell(FMT.format(a.getRaisedAt()), normal));
                    aTable.addCell(cell(a.getStatus(), normal));
                });
                doc.add(aTable);
            } else {
                doc.add(new Paragraph("No alerts raised during this operation.")
                        .setFont(normal).setFontColor(ColorConstants.GRAY));
            }

            addFooter(doc, normal);

        } catch (Exception e) {
            log.error("Error generating operation PDF: {}", e.getMessage(), e);
            throw new RuntimeException("PDF generation failed: " + e.getMessage());
        }

        return baos.toByteArray();
    }

    // ── PDF Helpers ──────────────────────────────────────────────

    private void addHeader(Document doc, com.itextpdf.kernel.font.PdfFont bold,
                           String title, String subtitle) throws Exception {
        doc.add(new Paragraph(title)
                .setFont(bold).setFontSize(18)
                .setFontColor(HEADER_COLOR)
                .setTextAlignment(TextAlignment.CENTER));
        doc.add(new Paragraph(subtitle)
                .setFont(bold).setFontSize(10)
                .setFontColor(ColorConstants.GRAY)
                .setTextAlignment(TextAlignment.CENTER));
        doc.add(new Paragraph("Generated: " + FMT.format(java.time.Instant.now()))
                .setFont(bold).setFontSize(9)
                .setFontColor(ColorConstants.GRAY)
                .setTextAlignment(TextAlignment.CENTER));
        doc.add(new Paragraph("\n"));
    }

    private void addSectionTitle(Document doc, com.itextpdf.kernel.font.PdfFont bold, String title)
            throws Exception {
        doc.add(new Paragraph(title)
                .setFont(bold).setFontSize(12)
                .setFontColor(HEADER_COLOR)
                .setMarginTop(12).setMarginBottom(4));
    }

    private void addRow(Table table, String label, String value,
                        com.itextpdf.kernel.font.PdfFont normal) {
        table.addCell(new Cell().add(new Paragraph(label).setFont(normal).setBold())
                .setBackgroundColor(new DeviceRgb(0xf0, 0xf4, 0xf8)));
        table.addCell(new Cell().add(new Paragraph(value).setFont(normal)));
    }

    private void addTableHeader(Table table, com.itextpdf.kernel.font.PdfFont bold, String... headers) {
        for (String h : headers) {
            table.addHeaderCell(new Cell()
                    .add(new Paragraph(h).setFont(bold))
                    .setBackgroundColor(HEADER_COLOR)
                    .setFontColor(ColorConstants.WHITE));
        }
    }

    private Cell cell(String text, com.itextpdf.kernel.font.PdfFont font) {
        return new Cell().add(new Paragraph(text).setFont(font));
    }

    private void addFooter(Document doc, com.itextpdf.kernel.font.PdfFont normal) {
        doc.add(new Paragraph("\n"));
        doc.add(new Paragraph("This is a system-generated report from CopMap Operations Platform. " +
                "For queries contact hr@copmap.in")
                .setFont(normal).setFontSize(8)
                .setFontColor(ColorConstants.GRAY)
                .setTextAlignment(TextAlignment.CENTER));
    }
}
