package com.saiteja.jobtracker.gmail;

public class DetectedApplication {
    private String gmailMessageId;
    private String company;
    private String role;
    private String subject;
    private String from;
    private String dateApplied; // ISO yyyy-MM-dd
    private String snippet;

    public DetectedApplication() {}

    public DetectedApplication(String gmailMessageId, String company, String role, String subject,
                                String from, String dateApplied, String snippet) {
        this.gmailMessageId = gmailMessageId;
        this.company = company;
        this.role = role;
        this.subject = subject;
        this.from = from;
        this.dateApplied = dateApplied;
        this.snippet = snippet;
    }

    public String getGmailMessageId() { return gmailMessageId; }
    public void setGmailMessageId(String gmailMessageId) { this.gmailMessageId = gmailMessageId; }

    public String getCompany() { return company; }
    public void setCompany(String company) { this.company = company; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }

    public String getFrom() { return from; }
    public void setFrom(String from) { this.from = from; }

    public String getDateApplied() { return dateApplied; }
    public void setDateApplied(String dateApplied) { this.dateApplied = dateApplied; }

    public String getSnippet() { return snippet; }
    public void setSnippet(String snippet) { this.snippet = snippet; }
}
