package com.saigonbite.ofdh.dataaccess;

import com.saigonbite.ofdh.domain.Brand;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Brands (UC3). Author: 523H0009. */
public interface BrandRepository extends JpaRepository<Brand, Long> {

    @Query("select b from Brand b where b.brandId in :ids and b.status = com.saigonbite.ofdh.domain.RecordStatus.Active "
            + "order by b.name")
    List<Brand> findAllActiveById(@Param("ids") Collection<Long> ids);

    @Query("select b from Brand b where b.status = com.saigonbite.ofdh.domain.RecordStatus.Active order by b.name")
    List<Brand> findAllActive();

    List<Brand> findAllByOrderByName();

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndBrandIdNot(String name, Long brandId);
}
