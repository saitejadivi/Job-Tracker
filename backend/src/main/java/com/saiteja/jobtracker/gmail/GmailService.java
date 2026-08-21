package com.saiteja.jobtracker.gmail;

import com.google.api.client.googleapis.auth.oauth2.*;
import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.http.HttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.services.gmail.Gmail;
import com.google.api.services.gmail.GmailScopes;
import com.google.api.services.gmail.model.ListMessagesResponse;
import com.google.api.services.gmail.model.Message;
import com.google.api.services.gmail.model.MessagePartHeader;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class GmailService {

    private static final List<String> SCOPES = List.of(GmailScopes.GMAIL_READONLY);

    private static final Set<String> ATS_DOMAINS = Set.of(
            "greenhouse.io", "lever.co", "myworkday.com", "icims.com", "taleo.net",
            "smartrecruiters.com", "jobvite.com", "ashbyhq.com", "breezy.hr",
            "indeedemail.com", "successfactors.com", "bamboohr.com", "workable.com"
    );

    private static final List<Pattern> ROLE_PATTERNS = List.of(
            Pattern.compile("for the (.+?) (?:position|role)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("application for (?:the )?(.+?)(?: at | with |$)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("applying to (?:the )?(.+?)(?: at | with |$)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("your application to (?:the )?(.+?)(?: at | with |$)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("interest in the (.+?) (?:position|role)\\b", Pattern.CASE_INSENSITIVE)
    );

    // Phrases that indicate a rejection, checked against subject + body.
    private static final List<Pattern> REJECTION_PATTERNS = List.of(
            Pattern.compile("\\bunfortunately\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bwe (?:have )?decided (?:to move forward|not to proceed)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bnot (?:be )?(?:moving|proceeding) forward\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bpursue other candidates\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bother candidates? whose\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bposition has been filled\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\brole has been filled\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bnot (?:been )?selected\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bwill not be moving\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bdecided to (?:go|proceed) with (?:another|other) candidates?\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bregret to inform\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bkeep your (?:resume|profile) on file\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bpursuing other applicants\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bnot a (?:match|fit) at this time\\b", Pattern.CASE_INSENSITIVE)
    );

    // Phrases suggesting the application moved to an interview stage.
    private static final List<Pattern> INTERVIEW_PATTERNS = List.of(
            Pattern.compile("\\bschedule (?:a|your) (?:call|interview)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\binterview (?:invitation|request)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bnext steps? in (?:the|our) (?:interview|hiring) process\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bwe('| a)?d like to (?:speak|chat|talk) with you\\b", Pattern.CASE_INSENSITIVE)
    );


    private static final List<Pattern> BODY_ROLE_PATTERNS = List.of(
            Pattern.compile("position of ([\\w][\\w\\s/&(),.-]{1,70}?)(?:[.,;\\n]|\\s+at\\b|\\s+with\\b)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("role of ([\\w][\\w\\s/&(),.-]{1,70}?)(?:[.,;\\n]|\\s+at\\b|\\s+with\\b)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("for the ([\\w][\\w\\s/&(),.-]{1,70}?)\\s+(?:position|role)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("job title:?\\s*([\\w][\\w\\s/&(),.-]{1,70}?)(?:[.,;\\n])", Pattern.CASE_INSENSITIVE),
            Pattern.compile("(?:^|\\n)\\s*role:?\\s*([\\w][\\w\\s/&(),.-]{1,70}?)(?:[.,;\\n])", Pattern.CASE_INSENSITIVE),
            Pattern.compile("applying for (?:the )?([\\w][\\w\\s/&(),.-]{1,70}?)(?:[.,;\\n]|\\s+at\\b|\\s+with\\b)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("application for (?:the )?([\\w][\\w\\s/&(),.-]{1,70}?)\\s+(?:position|role)\\b", Pattern.CASE_INSENSITIVE)
    );

    private final GoogleOAuthProperties props;
    private final GoogleAccountRepository accountRepository;
    private final com.saiteja.jobtracker.repository.JobApplicationRepository applicationRepository;
    private final ClaudeExtractionService claudeExtractionService;

    public GmailService(GoogleOAuthProperties props, GoogleAccountRepository accountRepository,
                         com.saiteja.jobtracker.repository.JobApplicationRepository applicationRepository,
                         ClaudeExtractionService claudeExtractionService) {
        this.props = props;
        this.accountRepository = accountRepository;
        this.applicationRepository = applicationRepository;
        this.claudeExtractionService = claudeExtractionService;
    }

    private HttpTransport transport() throws GeneralSecurityException, IOException {
        return GoogleNetHttpTransport.newTrustedTransport();
    }

    public String buildAuthUrl() {
        return new GoogleAuthorizationCodeRequestUrl(
                props.getClientId(), props.getRedirectUri(), SCOPES)
                .setAccessType("offline")
                .setApprovalPrompt("force")
                .build();
    }

    public void handleCallback(String code) throws IOException, GeneralSecurityException {
        GoogleTokenResponse tokenResponse = new GoogleAuthorizationCodeTokenRequest(
                transport(), GsonFactory.getDefaultInstance(),
                props.getClientId(), props.getClientSecret(), code, props.getRedirectUri())
                .execute();

        String email = fetchEmailAddress(tokenResponse.getAccessToken());

        GoogleAccount account = accountRepository.findTopByOrderByIdDesc().orElseGet(GoogleAccount::new);
        account.setAccessToken(tokenResponse.getAccessToken());
        if (tokenResponse.getRefreshToken() != null) {
            account.setRefreshToken(tokenResponse.getRefreshToken());
        }
        account.setAccessTokenExpiry(Instant.now().plusSeconds(tokenResponse.getExpiresInSeconds()));
        account.setEmailAddress(email);
        accountRepository.save(account);
    }

    private String fetchEmailAddress(String accessToken) throws GeneralSecurityException, IOException {
        Gmail gmail = gmailClient(accessToken);
        return gmail.users().getProfile("me").execute().getEmailAddress();
    }

    public boolean isConnected() {
        return accountRepository.findTopByOrderByIdDesc()
                .map(a -> a.getRefreshToken() != null)
                .orElse(false);
    }

    public String connectedEmail() {
        return accountRepository.findTopByOrderByIdDesc().map(GoogleAccount::getEmailAddress).orElse(null);
    }

    private String freshAccessToken() throws IOException, GeneralSecurityException {
        GoogleAccount account = accountRepository.findTopByOrderByIdDesc()
                .orElseThrow(() -> new IllegalStateException("Gmail is not connected"));

        if (account.getAccessTokenExpiry() != null && account.getAccessTokenExpiry().isAfter(Instant.now().plusSeconds(60))) {
            return account.getAccessToken();
        }

        GoogleTokenResponse refreshed = new GoogleRefreshTokenRequest(
                transport(), GsonFactory.getDefaultInstance(),
                account.getRefreshToken(), props.getClientId(), props.getClientSecret())
                .execute();

        account.setAccessToken(refreshed.getAccessToken());
        account.setAccessTokenExpiry(Instant.now().plusSeconds(refreshed.getExpiresInSeconds()));
        accountRepository.save(account);

        return account.getAccessToken();
    }

    private Gmail gmailClient(String accessToken) throws GeneralSecurityException, IOException {
        return new Gmail.Builder(transport(), GsonFactory.getDefaultInstance(),
                request -> request.getHeaders().setAuthorization("Bearer " + accessToken))
                .setApplicationName("job-tracker")
                .build();
    }

    public List<DetectedApplication> scanForApplications() throws IOException, GeneralSecurityException {
        String accessToken = freshAccessToken();
        Gmail gmail = gmailClient(accessToken);

        String query = "newer_than:180d ("
                + "subject:(application OR applying OR \"thank you for applying\" OR \"received your application\" "
                + "OR \"application received\" OR \"your application\" OR \"application status\" OR \"regarding your application\") "
                + "OR from:(" + String.join(" OR ", ATS_DOMAINS) + ") "
                + "OR \"thank you for your interest\" OR \"we regret to inform\" OR \"other candidates\" "
                + "OR \"decided to move forward with other\" OR \"position has been filled\""
                + ")";

        List<Message> refs = new ArrayList<>();
        String pageToken = null;
        int pagesFetched = 0;

        do {
            ListMessagesResponse listResponse = gmail.users().messages().list("me")
                    .setQ(query)
                    .setMaxResults(100L)
                    .setPageToken(pageToken)
                    .execute();

            if (listResponse.getMessages() != null) {
                refs.addAll(listResponse.getMessages());
            }
            pageToken = listResponse.getNextPageToken();
            pagesFetched++;
        } while (pageToken != null && pagesFetched < 3); // cap at ~300 messages

        if (refs.isEmpty()) return new ArrayList<>();

        List<String> allIds = refs.stream().map(Message::getId).toList();
        Set<String> alreadyImported = applicationRepository.findByImportedGmailMessageIdIn(allIds).stream()
                .map(com.saiteja.jobtracker.model.JobApplication::getImportedGmailMessageId)
                .collect(java.util.stream.Collectors.toSet());

        List<Message> toProcess = refs.stream()
                .filter(r -> !alreadyImported.contains(r.getId()))
                .toList();

        if (toProcess.isEmpty()) return new ArrayList<>();

        // Process concurrently - each message needs a body fetch and (if configured) an AI call,
        // both of which are network round trips slow enough that doing 100+ of them serially
        // would make a scan take minutes. A small bounded pool keeps this fast without hammering
        // the Gmail or Claude APIs too hard at once.
        java.util.concurrent.ExecutorService executor = java.util.concurrent.Executors.newFixedThreadPool(8);
        try {
            List<java.util.concurrent.Future<DetectedApplication>> futures = new ArrayList<>();
            for (Message ref : toProcess) {
                futures.add(executor.submit(() -> processMessage(gmail, ref)));
            }

            List<DetectedApplication> results = new ArrayList<>();
            for (java.util.concurrent.Future<DetectedApplication> f : futures) {
                try {
                    DetectedApplication d = f.get();
                    if (d != null) results.add(d);
                } catch (Exception e) {
                    // skip messages that failed to process rather than failing the whole scan
                }
            }
            return results;
        } finally {
            executor.shutdown();
        }
    }

    private DetectedApplication processMessage(Gmail gmail, Message ref) throws IOException {
        Message full = gmail.users().messages().get("me", ref.getId())
                .setFormat("metadata")
                .setMetadataHeaders(List.of("Subject", "From"))
                .execute();

        String subject = header(full, "Subject");
        String from = header(full, "From");
        String snippet = full.getSnippet();
        String dateApplied = full.getInternalDate() != null
                ? Instant.ofEpochMilli(full.getInternalDate())
                    .atZone(ZoneId.systemDefault())
                    .format(DateTimeFormatter.ISO_LOCAL_DATE)
                : null;

        // Always read the full body now - subject lines alone miss too much,
        // both for role/company accuracy and for detecting rejections.
        String body = fetchBodyText(gmail, ref.getId());

        String company = "";
        String role = "";
        String status = "";

        if (claudeExtractionService.isConfigured()) {
            ClaudeExtractionService.ExtractionResult ai = claudeExtractionService.extract(subject, from, body);
            if (ai != null) {
                company = ai.company() == null ? "" : ai.company();
                role = ai.role() == null ? "" : ai.role();
                status = ai.status() == null ? "" : ai.status();
            }
        }

        // Fall back to regex heuristics for anything the AI didn't fill in
        // (AI not configured, call failed, or it left a field blank).
        if (role.isBlank()) {
            role = guessRole(subject);
            if (role.isBlank()) role = guessRoleFromBody(body);
        }
        if (company.isBlank() || looksLikeAddress(company)) {
            String fallbackCompany = guessCompany(from, subject);
            if (looksLikeAddress(fallbackCompany) || fallbackCompany.isBlank()) {
                String bodyCompany = guessCompanyFromBody(body);
                if (!bodyCompany.isBlank()) fallbackCompany = bodyCompany;
            }
            if (!fallbackCompany.isBlank()) company = fallbackCompany;
        }
        if (status.isBlank()) {
            status = classifyStatus(subject, body);
        }

        return new DetectedApplication(ref.getId(), company, role, subject, from, dateApplied, snippet, status);
    }

    /** Looks for rejection or interview-stage language in the subject + body; defaults to APPLIED. */
    private String classifyStatus(String subject, String body) {
        String combined = ((subject == null ? "" : subject) + " " + (body == null ? "" : body));

        for (Pattern p : REJECTION_PATTERNS) {
            if (p.matcher(combined).find()) return "REJECTED";
        }
        for (Pattern p : INTERVIEW_PATTERNS) {
            if (p.matcher(combined).find()) return "INTERVIEWING";
        }
        return "APPLIED";
    }

    private String header(Message message, String name) {
        if (message.getPayload() == null || message.getPayload().getHeaders() == null) return null;
        for (MessagePartHeader h : message.getPayload().getHeaders()) {
            if (h.getName().equalsIgnoreCase(name)) return h.getValue();
        }
        return null;
    }

    private String guessCompany(String from, String subject) {
        if (from == null) return "";

        String displayName = "";
        String domain = "";

        Matcher m = Pattern.compile("\"?([^\"<]*)\"?\\s*<([^>]+)>").matcher(from);
        if (m.find()) {
            displayName = m.group(1).trim();
            String email = m.group(2).trim();
            int at = email.indexOf('@');
            if (at >= 0) domain = email.substring(at + 1).toLowerCase();
        } else {
            domain = from.toLowerCase();
        }

        boolean isAtsDomain = ATS_DOMAINS.stream().anyMatch(domain::contains);

        String cleanedName = displayName
                .replaceAll("(?i)\\b(careers?|recruiting|talent acquisition|hr team|no.?reply|notifications?|jobs?)\\b", "")
                .replaceAll("\\s{2,}", " ")
                .trim();

        // When the sending domain is a generic ATS platform, the display name and domain
        // don't tell us the actual company - the subject line is more reliable here.
        if (isAtsDomain || cleanedName.isBlank()) {
            String s = subject == null ? "" : subject;
            Matcher withMatch = Pattern.compile("(?:application )?with ([A-Z][\\w&.,' -]{1,40}?)(?:[.!]|\\s*$)").matcher(s);
            if (withMatch.find()) {
                return withMatch.group(1).trim();
            }
            Matcher atMatch = Pattern.compile("\\bat ([A-Z][\\w&.,' -]{1,40}?)(?:[.!]|\\s*$)").matcher(s);
            if (atMatch.find()) {
                return atMatch.group(1).trim();
            }
        }

        if (!isAtsDomain && !cleanedName.isBlank()) {
            return cleanedName;
        }

        if (!isAtsDomain && !domain.isBlank()) {
            String label = domain.split("\\.")[0];
            return capitalize(label);
        }

        return !cleanedName.isBlank() ? cleanedName : capitalize(domain.split("\\.")[0]);
    }

    private String guessRole(String subject) {
        if (subject == null) return "";
        for (Pattern p : ROLE_PATTERNS) {
            Matcher m = p.matcher(subject);
            if (m.find()) {
                return m.group(1).trim();
            }
        }
        return "";
    }

    private boolean looksLikeAddress(String company) {
        if (company == null) return false;
        return company.matches(".*\\d.*")
                || Pattern.compile("\\b(drive|street|st\\.|road|rd\\.|avenue|ave\\.|suite|floor|headquarters|hq|blvd|way|lane)\\b", Pattern.CASE_INSENSITIVE)
                        .matcher(company).find();
    }

    /** Fetches the message body (preferring plain text, falling back to stripped HTML), capped to keep parsing fast. */
    private String fetchBodyText(Gmail gmail, String messageId) {
        try {
            Message full = gmail.users().messages().get("me", messageId).setFormat("full").execute();
            if (full.getPayload() == null) return "";
            String text = extractPlainText(full.getPayload());
            if (text == null) text = "";
            if (text.length() > 4000) text = text.substring(0, 4000);
            return text;
        } catch (Exception e) {
            return "";
        }
    }

    private String extractPlainText(com.google.api.services.gmail.model.MessagePart part) {
        if (part == null) return null;

        if (part.getParts() != null && !part.getParts().isEmpty()) {
            String plain = null;
            String html = null;
            for (com.google.api.services.gmail.model.MessagePart sub : part.getParts()) {
                String found = extractPlainText(sub);
                if (found == null) continue;
                if ("text/plain".equalsIgnoreCase(sub.getMimeType())) plain = found;
                else if ("text/html".equalsIgnoreCase(sub.getMimeType())) html = found;
                else if (plain == null) plain = found;
            }
            if (plain != null) return plain;
            if (html != null) return stripHtml(html);
            return null;
        }

        if (part.getBody() != null && part.getBody().getData() != null) {
            byte[] decoded = Base64.getUrlDecoder().decode(part.getBody().getData());
            String text = new String(decoded, java.nio.charset.StandardCharsets.UTF_8);
            return "text/html".equalsIgnoreCase(part.getMimeType()) ? stripHtml(text) : text;
        }

        return null;
    }

    private String stripHtml(String html) {
        return html.replaceAll("(?is)<(script|style)[^>]*>.*?</\\1>", " ")
                .replaceAll("(?s)<[^>]+>", " ")
                .replaceAll("&nbsp;", " ")
                .replaceAll("\\s{2,}", " ")
                .trim();
    }

    private String guessRoleFromBody(String body) {
        if (body == null || body.isBlank()) return "";
        for (Pattern p : BODY_ROLE_PATTERNS) {
            Matcher m = p.matcher(body);
            if (m.find()) {
                String candidate = m.group(1).trim();
                if (candidate.length() >= 3 && candidate.length() <= 80) {
                    return candidate;
                }
            }
        }
        return "";
    }

    private String guessCompanyFromBody(String body) {
        if (body == null || body.isBlank()) return "";
        Matcher withMatch = Pattern.compile("with ([A-Z][\\w&.,' -]{1,40}?)(?:[.,;\\n]|\\s+(?:for|regarding|team))", Pattern.CASE_INSENSITIVE).matcher(body);
        if (withMatch.find()) return withMatch.group(1).trim();

        Matcher atMatch = Pattern.compile("(?:joining|at|@) ([A-Z][\\w&.,' -]{1,40}?)(?:[.,;\\n]|\\s+(?:for|regarding|team))", Pattern.CASE_INSENSITIVE).matcher(body);
        if (atMatch.find()) return atMatch.group(1).trim();

        return "";
    }

    private String capitalize(String s) {
        if (s == null || s.isBlank()) return "";
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
