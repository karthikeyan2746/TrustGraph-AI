package com.trustgraph.repository;

import com.trustgraph.entity.CaseNote;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
public interface CaseNoteRepository extends JpaRepository<CaseNote, Long> { List<CaseNote> findByFraudCaseIdOrderByCreatedAtAsc(Long caseId); }
