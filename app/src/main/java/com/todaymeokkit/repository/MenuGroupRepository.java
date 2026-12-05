package com.todaymeokkit.repository;

import com.todaymeokkit.domain.MenuGroup;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MenuGroupRepository extends JpaRepository<MenuGroup, Long> {
    Optional<MenuGroup> findByInviteHash(byte[] inviteHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select g from MenuGroup g where g.id = :id")
    Optional<MenuGroup> findByIdForUpdate(@Param("id") Long id);

    @Query("select g from MenuGroup g, GroupMember m where m.groupId = g.id and m.userId = :userId order by g.name, g.id")
    List<MenuGroup> findByMember(@Param("userId") Long userId);
}
