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

    private final GoogleOAuthProperties props;
    private final GoogleAccountRepository accountRepository;
    private final com.saiteja.jobtracker.repository.JobApplicationRepository applicationRepository;

    public GmailService(GoogleOAuthProperties props, GoogleAccountRepository accountRepository,
                         com.saiteja.jobtracker.repository.JobApplicationRepository applicationRepository) {
        this.props = props;
        this.accountRepository = accountRepository;
        this.applicationRepository = applicationRepository;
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

        String query = "newer_than:180d (subject:(application OR applying OR \"thank you for applying\" OR "
                + "\"received your application\" OR \"application received\") OR from:(" + String.join(" OR ", ATS_DOMAINS) + "))";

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

        List<DetectedApplication> results = new ArrayList<>();

        for (Message ref : refs) {
            if (alreadyImported.contains(ref.getId())) continue;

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

            String company = guessCompany(from, subject);
            String role = guessRole(subject);

            results.add(new DetectedApplication(ref.getId(), company, role, subject, from, dateApplied, snippet));
        }

        return results;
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

    private String capitalize(String s) {
        if (s == null || s.isBlank()) return "";
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
