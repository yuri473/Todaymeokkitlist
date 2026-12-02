package com.todaymeokkit.repository;

import com.todaymeokkit.domain.Menu;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MenuRepository extends JpaRepository<Menu, Long> {
    List<Menu> findByDefaultPositionNotNullOrderByDefaultPosition();
}
