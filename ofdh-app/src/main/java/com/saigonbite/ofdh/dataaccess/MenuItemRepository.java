package com.saigonbite.ofdh.dataaccess;

import com.saigonbite.ofdh.domain.MenuItem;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** Menu items across all brands (S2 catalog management). Author: 523H0009. */
public interface MenuItemRepository extends JpaRepository<MenuItem, Long> {

    @Query("select i from MenuItem i join fetch i.brand b order by b.name, i.nameEn")
    List<MenuItem> findAllWithBrandOrderByBrandAndName();
}
