package com.saiteja.jobtracker.gmail;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Uses Claude to actually read each candidate email and extract company, role, and status -
 * far more reliable than regex for messy real-world subject lines and email bodies.
 * Falls back gracefully (returns null) if no API key is configured, so the app still works
 * with the regex heuristics alone if this isn't set up.
 */
@Component
public class ClaudeExtractionService {

    @Value("${anthropic.api-key:}")
    private String apiKey;

    private static final String MODEL = "claude-haiku-4-5-20251001";
    private static final String SYSTEM_PROMPT = """
            You read job-application-related emails and extract structured data. Given the sender, \
            subject, and body of an email, determine:
            - company: the actual hiring company's name. Look past ATS platforms (Greenhouse, Lever, \
            Workday, iCIMS, etc.) to the real employer - their name is usually in the email body even \
            when the sender domain is the ATS platform.
            - role: the specific job title/position referenced.
            - status: one of APPLIED, REJECTED, INTERVIEWING, OFFER - based on the actual content and \
            tone. REJECTED means the email clearly declines the candidate ("unfortunately", "moving \
            forward with other candidates", "position has been filled", etc). INTERVIEWING means it \
            invites a call/interview or discusses next steps. OFFER means an offer was extended. \
            Otherwise APPLIED.

            Respond with ONLY a JSON object, no markdown fences, no preamble:
            {"company": "...", "role": "...", "status": "APPLIED"}

            If this email is not actually about a job application (spam, newsletter, unrelated), respond:
            {"company": "", "role": "", "status": ""}

            Keep company and role concise. Make your best reasonable guess rather than leaving fields \
            blank when the email is genuinely about a job application.
            """;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private final ObjectMapper mapper = new ObjectMapper();

    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }

    public ExtractionResult extract(String subject, String from, String body) {
        if (!isConfigured()) return null;

        String userContent = "From: " + nullToEmpty(from) + "\nSubject: " + nullToEmpty(subject)
                + "\n\nBody:\n" + truncate(nullToEmpty(body), 3000);

        try {
            Map<String, Object> requestMap = new LinkedHashMap<>();
            requestMap.put("model", MODEL);
            requestMap.put("max_tokens", 300);
            requestMap.put("system", SYSTEM_PROMPT);
            requestMap.put("messages", List.of(Map.of("role", "user", "content", userContent)));

            String requestBody = mapper.writeValueAsString(requestMap);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.anthropic.com/v1/messages"))
                    .header("Content-Type", "application/json")
                    .header("x-api-key", apiKey)
                    .header("anthropic-version", "2023-06-01")
                    .timeout(Duration.ofSeconds(25))
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) return null;

            JsonNode root = mapper.readTree(response.body());
            String text = null;
            for (JsonNode block : root.path("content")) {
                if ("text".equals(block.path("type").asText())) {
                    text = block.path("text").asText();
                    break;
                }
            }
            if (text == null) return null;

            String cleaned = text.replaceAll("```json|```", "").trim();
            JsonNode parsed = mapper.readTree(cleaned);

            return new ExtractionResult(
                    parsed.path("company").asText(""),
                    parsed.path("role").asText(""),
                    parsed.path("status").asText("")
            );
        } catch (Exception e) {
            return null; // caller falls back to regex heuristics
        }
    }

    private String truncate(String s, int max) {
        return s.length() > max ? s.substring(0, max) : s;
    }

    private String nullToEmpty(String s) {
        return s == null ? "" : s;
    }

    public record ExtractionResult(String company, String role, String status) {}
}
