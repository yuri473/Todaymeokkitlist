package com.todaymeokkit.repository;

import com.todaymeokkit.domain.GuestIdentity;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GuestIdentityRepository extends JpaRepository<GuestIdentity, Long> {
    Optional<GuestIdentity> findByTokenHash(byte[] tokenHash);
}
