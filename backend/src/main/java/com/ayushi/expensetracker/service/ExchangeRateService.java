package com.ayushi.expensetracker.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Looks up exchange rates from the free Frankfurter API (no key needed).
 * Rates are cached per currency pair and day, and a rate can always be supplied manually.
 */
@Service
public class ExchangeRateService {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RateResponse(BigDecimal rate) {}

    private final RestTemplate restTemplate;
    private final String baseUrl;
    private final Map<String, BigDecimal> cache = new ConcurrentHashMap<>();

    public ExchangeRateService(
            @Value("${fx.api.base-url:https://api.frankfurter.dev/v2}") String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(5000);
        this.restTemplate = new RestTemplate(factory);
        this.baseUrl = baseUrl;
    }

    /**
     * @param manualRate optional rate supplied by the user; used as given when currencies differ
     * @return how many units of "to" one unit of "from" is worth
     */
    public BigDecimal resolveRate(String from, String to, LocalDate date, BigDecimal manualRate) {
        String fromCode = normalize(from);
        String toCode = normalize(to);

        if (fromCode.equals(toCode)) {
            return BigDecimal.ONE;
        }
        if (manualRate != null) {
            if (manualRate.signum() <= 0) {
                throw new IllegalArgumentException("Exchange rate must be positive");
            }
            return manualRate;
        }

        // Today and future dates use the latest rate (null day); past dates use that day's rate
        LocalDate day = (date != null && date.isBefore(LocalDate.now())) ? date : null;
        String key = fromCode + ">" + toCode + "@" + (day == null ? LocalDate.now() : day);

        BigDecimal cached = cache.get(key);
        if (cached != null) {
            return cached;
        }

        BigDecimal rate = fetch(fromCode, toCode, day);
        cache.put(key, rate);
        return rate;
    }

    private BigDecimal fetch(String from, String to, LocalDate day) {
        String url = baseUrl + "/rate/" + from.toLowerCase() + "/" + to.toLowerCase()
                + (day != null ? "?date=" + day : "");
        try {
            RateResponse response = restTemplate.getForObject(url, RateResponse.class);
            if (response == null || response.rate() == null || response.rate().signum() <= 0) {
                throw new IllegalArgumentException("No exchange rate available for " + from + " to " + to);
            }
            return response.rate();
        } catch (HttpClientErrorException e) {
            throw new IllegalArgumentException("No exchange rate available for " + from + " to " + to
                    + ". Check the currency codes, or send an exchangeRate yourself.");
        } catch (RestClientException e) {
            throw new IllegalArgumentException(
                    "Could not fetch the exchange rate right now. Send an exchangeRate in the request to continue.");
        }
    }

    private String normalize(String code) {
        if (code == null) {
            throw new IllegalArgumentException("Currency code is required");
        }
        String upper = code.trim().toUpperCase();
        if (!upper.matches("[A-Z]{3}")) {
            throw new IllegalArgumentException("Invalid currency code: " + code);
        }
        return upper;
    }
}
