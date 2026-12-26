package com.ayushi.expensetracker.controller;

import com.ayushi.expensetracker.dto.ForecastResult;
import com.ayushi.expensetracker.service.ForecastService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/forecast")
public class ForecastController {

    private final ForecastService forecastService;

    public ForecastController(ForecastService forecastService) {
        this.forecastService = forecastService;
    }

    // months = how far back to look (1 to 24). target = next | current.
    @GetMapping("/overall")
    public ResponseEntity<ForecastResult> overall(
            @RequestParam(defaultValue = "6") int months,
            @RequestParam(defaultValue = "next") String target,
            @RequestParam(defaultValue = "INR") String currency,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf,
            Authentication authentication) {
        return ResponseEntity.ok(forecastService.getForecast(
                authentication.getName(), null, months, target, asOf, currency));
    }

    @GetMapping("/category/{category}")
    public ResponseEntity<ForecastResult> category(
            @PathVariable String category,
            @RequestParam(defaultValue = "6") int months,
            @RequestParam(defaultValue = "next") String target,
            @RequestParam(defaultValue = "INR") String currency,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf,
            Authentication authentication) {
        return ResponseEntity.ok(forecastService.getForecast(
                authentication.getName(), category, months, target, asOf, currency));
    }
}