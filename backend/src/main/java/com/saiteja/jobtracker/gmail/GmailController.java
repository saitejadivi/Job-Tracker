package com.saiteja.jobtracker.gmail;

import com.saiteja.jobtracker.model.ApplicationStatus;
import com.saiteja.jobtracker.model.JobApplication;
import com.saiteja.jobtracker.service.JobApplicationService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/gmail")
public class GmailController {

    private final GmailService gmailService;
    private final JobApplicationService applicationService;
    private final GoogleOAuthProperties props;

    public GmailController(GmailService gmailService, JobApplicationService applicationService, GoogleOAuthProperties props) {
        this.gmailService = gmailService;
        this.applicationService = applicationService;
        this.props = props;
    }

    @GetMapping("/auth-url")
    public Map<String, String> authUrl() {
        return Map.of("url", gmailService.buildAuthUrl());
    }

    @GetMapping("/callback")
    public void callback(@RequestParam String code, HttpServletResponse response) throws IOException {
        try {
            gmailService.handleCallback(code);
            response.sendRedirect(props.getFrontendUrl() + "?gmail=connected");
        } catch (GeneralSecurityException | IOException e) {
            response.sendRedirect(props.getFrontendUrl() + "?gmail=error");
        }
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        return Map.of(
                "connected", gmailService.isConnected(),
                "email", gmailService.connectedEmail() == null ? "" : gmailService.connectedEmail()
        );
    }

    @PostMapping("/scan")
    public List<DetectedApplication> scan() throws IOException, GeneralSecurityException {
        return gmailService.scanForApplications();
    }

    @PostMapping("/import")
    public Map<String, Integer> importApplications(@RequestBody List<DetectedApplication> approved) {
        int count = 0;
        for (DetectedApplication d : approved) {
            JobApplication app = new JobApplication();
            app.setCompany(blankToPlaceholder(d.getCompany(), "Unknown company"));
            app.setRole(blankToPlaceholder(d.getRole(), "Unknown role"));
            app.setStatus(parseStatus(d.getStatus()));
            app.setDateApplied(d.getDateApplied() != null ? LocalDate.parse(d.getDateApplied()) : LocalDate.now());
            app.setNotes("Auto-detected from Gmail: \"" + d.getSubject() + "\"");
            app.setImportedGmailMessageId(d.getGmailMessageId());
            applicationService.create(app);
            count++;
        }
        return Map.of("imported", count);
    }

    private String blankToPlaceholder(String value, String placeholder) {
        return (value == null || value.isBlank()) ? placeholder : value;
    }

    private ApplicationStatus parseStatus(String status) {
        if (status == null || status.isBlank()) return ApplicationStatus.APPLIED;
        try {
            return ApplicationStatus.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return ApplicationStatus.APPLIED;
        }
    }
}
