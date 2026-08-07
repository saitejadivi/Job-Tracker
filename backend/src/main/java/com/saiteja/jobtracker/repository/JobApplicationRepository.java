package com.saiteja.jobtracker.repository;

import com.saiteja.jobtracker.model.ApplicationStatus;
import com.saiteja.jobtracker.model.JobApplication;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface JobApplicationRepository extends JpaRepository<JobApplication, Long> {
    List<JobApplication> findByStatus(ApplicationStatus status);
    List<JobApplication> findByCompanyContainingIgnoreCase(String company);
    List<JobApplication> findByImportedGmailMessageIdIn(List<String> messageIds);
}
