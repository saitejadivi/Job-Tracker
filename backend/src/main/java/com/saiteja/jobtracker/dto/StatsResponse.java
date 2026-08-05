package com.saiteja.jobtracker.dto;

import java.util.Map;

public class StatsResponse {
    private long total;
    private Map<String, Long> byStatus;
    private double interviewRate;
    private double offerRate;

    public StatsResponse(long total, Map<String, Long> byStatus, double interviewRate, double offerRate) {
        this.total = total;
        this.byStatus = byStatus;
        this.interviewRate = interviewRate;
        this.offerRate = offerRate;
    }

    public long getTotal() {
        return total;
    }

    public Map<String, Long> getByStatus() {
        return byStatus;
    }

    public double getInterviewRate() {
        return interviewRate;
    }

    public double getOfferRate() {
        return offerRate;
    }
}
