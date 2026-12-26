package com.ayushi.expensetracker.service;

import com.ayushi.expensetracker.dto.TrendResponse;
import com.ayushi.expensetracker.exception.ForecastUnavailableException;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.List;

/**
 * The only place Spring Boot talks to the Python (Flask + scikit-learn) forecast service.
 */
@Service
public class ForecastClientService {

    private static final Logger log = LoggerFactory.getLogger(ForecastClientService.class);

    public record MonthPoint(String month, double amount) {}

    public record ForecastRequest(List<MonthPoint> history, String targetMonth) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ForecastResponse(double predictedAmount, String method, int monthsUsed,
                                   Double rangeLow, Double rangeHigh, Double trendPerMonth,
                                   String confidenceNote) {}

    private final RestTemplate restTemplate;
    private final String baseUrl;

    public ForecastClientService(@Value("${ml.service.base-url:http://localhost:5000}") String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(10000);
        this.restTemplate = new RestTemplate(factory);
        this.baseUrl = baseUrl;
    }

    public ForecastResponse forecast(List<TrendResponse.MonthlyTotal> history, String targetMonth) {
        List<MonthPoint> points = history.stream()
                .map(m -> new MonthPoint(m.month(), m.amount().doubleValue()))
                .toList();

        try {
            ForecastResponse response = restTemplate.postForObject(
                    baseUrl + "/forecast", new ForecastRequest(points, targetMonth), ForecastResponse.class);
            if (response == null) {
                throw new ForecastUnavailableException("The forecast service returned an empty response");
            }
            return response;
        } catch (RestClientException e) {
            log.warn("Forecast service call failed: {}", e.getMessage());
            throw new ForecastUnavailableException(
                    "The forecast service is not available right now. Make sure the ml-service is running.");
        }
    }
}