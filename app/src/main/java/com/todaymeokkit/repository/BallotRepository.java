package com.todaymeokkit.repository;

import com.todaymeokkit.domain.Ballot;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BallotRepository extends JpaRepository<Ballot, Long> {
    List<Ballot> findByPhaseIdOrderBySubmittedAtAscIdAsc(Long phaseId);
}
