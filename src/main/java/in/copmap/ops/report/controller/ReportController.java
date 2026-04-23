package in.copmap.ops.report.controller;

import in.copmap.ops.report.service.ReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Reports", description = "PDF report generation for patrols and operations")
public class ReportController {

    private final ReportService reportService;

    @GetMapping("/patrols/{id}")
    @PreAuthorize("hasAnyRole('SHO','SUPERVISOR','ADMIN')")
    @Operation(summary = "Download patrol summary as PDF")
    public ResponseEntity<byte[]> patrolReport(@PathVariable UUID id) {
        byte[] pdf = reportService.generatePatrolReport(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"patrol-" + id + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    @GetMapping("/operations/{id}")
    @PreAuthorize("hasAnyRole('SHO','SUPERVISOR','ADMIN')")
    @Operation(summary = "Download operation (Bandobast/Nakabandi) summary as PDF")
    public ResponseEntity<byte[]> operationReport(@PathVariable UUID id) {
        byte[] pdf = reportService.generateOperationReport(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"operation-" + id + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
}
