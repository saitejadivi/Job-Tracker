package com.saiteja.jobtracker.service;

import com.saiteja.jobtracker.dto.StatsResponse;
import com.saiteja.jobtracker.model.ApplicationStatus;
import com.saiteja.jobtracker.model.JobApplication;
import com.saiteja.jobtracker.repository.JobApplicationRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class JobApplicationService {

    private final JobApplicationRepository repository;

    public JobApplicationService(JobApplicationRepository repository) {
        this.repository = repository;
    }

    public List<JobApplication> findAll() {
        return repository.findAll();
    }

    public JobApplication findById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Application not found with id " + id));
    }

    public JobApplication create(JobApplication application) {
        return repository.save(application);
    }

    public JobApplication update(Long id, JobApplication updated) {
        JobApplication existing = findById(id);
        existing.setCompany(updated.getCompany());
        existing.setRole(updated.getRole());
        existing.setStatus(updated.getStatus());
        existing.setDateApplied(updated.getDateApplied());
        existing.setFollowUpDate(updated.getFollowUpDate());
        existing.setResumeVersion(updated.getResumeVersion());
        existing.setJobUrl(updated.getJobUrl());
        existing.setContactName(updated.getContactName());
        existing.setContactEmail(updated.getContactEmail());
        existing.setNotes(updated.getNotes());
        return repository.save(existing);
    }

    public void delete(Long id) {
        repository.deleteById(id);
    }

    public StatsResponse getStats() {
        List<JobApplication> all = repository.findAll();
        long total = all.size();

        Map<String, Long> byStatus = all.stream()
                .collect(Collectors.groupingBy(a -> a.getStatus().name(), Collectors.counting()));

        long interviewingOrBeyond = all.stream()
                .filter(a -> a.getStatus() == ApplicationStatus.INTERVIEWING
                        || a.getStatus() == ApplicationStatus.OFFER)
                .count();

        long offers = byStatus.getOrDefault(ApplicationStatus.OFFER.name(), 0L);

        double interviewRate = total == 0 ? 0.0 : (interviewingOrBeyond * 100.0) / total;
        double offerRate = total == 0 ? 0.0 : (offers * 100.0) / total;

        return new StatsResponse(total, byStatus, round(interviewRate), round(offerRate));
    }

    private double round(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
