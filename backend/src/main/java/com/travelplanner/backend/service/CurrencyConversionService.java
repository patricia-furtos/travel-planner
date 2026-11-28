package com.travelplanner.backend.service;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Currency;
import java.util.Locale;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class CurrencyConversionService {

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    @Value("${app.exchange-rates.url:https://api.frankfurter.dev/v1/latest}")
    private String ratesUrl;

    public RateQuote getRate(String fromCurrency, String toCurrency) {
        if (fromCurrency.equals(toCurrency)) {
            return new RateQuote(BigDecimal.ONE, LocalDate.now());
        }

        String encodedBase = URLEncoder.encode(fromCurrency, StandardCharsets.UTF_8);
        String encodedSymbol = URLEncoder.encode(toCurrency, StandardCharsets.UTF_8);
        URI uri = URI.create(ratesUrl + "?base=" + encodedBase + "&symbols=" + encodedSymbol);
        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(8))
                .header("Accept", "application/json")
                .GET()
                .build();

        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Serviciul de schimb valutar nu este disponibil.");
            }

            JsonNode payload = objectMapper.readTree(response.body());
            JsonNode rateNode = payload.path("rates").path(toCurrency);
            if (!rateNode.isNumber()) {
                throw new ResponseStatusException(
                        HttpStatus.UNPROCESSABLE_ENTITY,
                        "Conversia dintre monedele selectate nu este disponibilă.");
            }
            return new RateQuote(
                    rateNode.decimalValue(),
                    LocalDate.parse(payload.path("date").asText()));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Conversia valutară a fost întreruptă.",
                    exception);
        } catch (IOException | java.time.DateTimeException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Nu s-a putut obține cursul valutar.",
                    exception);
        }
    }

    public String normalizeCurrency(String currency) {
        if (currency == null || !currency.trim().matches("[A-Za-z]{3}")) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Moneda trebuie să fie un cod ISO 4217 valid.");
        }
        String normalized = currency.trim().toUpperCase(Locale.ROOT);
        try {
            if (Currency.getInstance(normalized).getDefaultFractionDigits() < 0) {
                throw new IllegalArgumentException("Currency has no minor-unit definition.");
            }
            return normalized;
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Moneda trebuie să fie un cod ISO 4217 valid.",
                    exception);
        }
    }

    public record RateQuote(BigDecimal rate, LocalDate date) {
    }
}
