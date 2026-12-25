package com.ayushi.expensetracker.controller;

import com.ayushi.expensetracker.dto.TrackerSummary;
import com.ayushi.expensetracker.dto.TrendResponse;
import com.ayushi.expensetracker.service.TrackerService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.YearMonth;

@RestController
@RequestMapping("/api/tracker")
public class TrackerController {

    private final TrackerService trackerService;

    public TrackerController(TrackerService trackerService) {
        this.trackerService = trackerService;
    }

    // month (yyyy-MM) and asOf (yyyy-MM-dd) default to today. asOf is handy for testing with fixed dates.
    @GetMapping("/summary")
    public ResponseEntity<TrackerSummary> summary(
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf,
            @RequestParam(defaultValue = "INR") String currency,
            Authentication authentication) {
        return ResponseEntity.ok(trackerService.getSummary(authentication.getName(), month, asOf, currency));
    }

    @GetMapping("/trend")
    public ResponseEntity<TrendResponse> trend(
            @RequestParam(defaultValue = "6") int months,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf,
            @RequestParam(defaultValue = "INR") String currency,
            Authentication authentication) {
        return ResponseEntity.ok(
                trackerService.getTrend(authentication.getName(), months, category, asOf, currency));
    }
}