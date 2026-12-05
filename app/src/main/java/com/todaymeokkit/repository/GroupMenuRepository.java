package com.todaymeokkit.repository;

import com.todaymeokkit.domain.GroupMenu;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GroupMenuRepository extends JpaRepository<GroupMenu, GroupMenu.Key> {
    List<GroupMenu> findByGroupIdOrderByPosition(Long groupId);

    /** 대량 삭제 후 영속성 컨텍스트를 비워, 같은 키로 다시 넣을 때 지워진 행을 갱신하려 하지 않게 한다. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from GroupMenu g where g.groupId = :groupId")
    void deleteByGroup(@Param("groupId") Long groupId);
}
