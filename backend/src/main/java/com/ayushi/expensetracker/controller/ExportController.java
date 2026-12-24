package com.ayushi.expensetracker.controller;

import com.ayushi.expensetracker.service.PdfExportService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/groups/{groupId}/export")
public class ExportController {

    private final PdfExportService pdfExportService;

    public ExportController(PdfExportService pdfExportService) {
        this.pdfExportService = pdfExportService;
    }

    @GetMapping("/pdf")
    public ResponseEntity<byte[]> exportPdf(@PathVariable Long groupId, Authentication authentication) {
        byte[] pdf = pdfExportService.buildGroupSummary(groupId, authentication.getName());

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("group-" + groupId + "-summary.pdf").build().toString())
                .body(pdf);
    }
}