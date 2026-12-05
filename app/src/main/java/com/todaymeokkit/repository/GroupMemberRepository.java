package com.todaymeokkit.repository;

import com.todaymeokkit.domain.GroupMember;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GroupMemberRepository extends JpaRepository<GroupMember, GroupMember.Key> {
    boolean existsByGroupIdAndUserId(Long groupId, Long userId);
    List<GroupMember> findByGroupIdOrderByJoinedAt(Long groupId);
    int countByGroupId(Long groupId);
}
