package com.saigonbite.ofdh.dataaccess;

import com.saigonbite.ofdh.domain.HubMenuItem;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Hub menu items (UC1, S1). Author: 523H0009. */
public interface HubMenuItemRepository extends JpaRepository<HubMenuItem, HubMenuItem.Key> {

    @Query("select hmi from HubMenuItem hmi join fetch hmi.item i join fetch i.brand "
            + "where hmi.hub.hubId = :hubId and i.itemId in :itemIds")
    List<HubMenuItem> findByHubAndItems(@Param("hubId") Long hubId, @Param("itemIds") Collection<Long> itemIds);

    /** FR1: the menu a customer sees at one hub (available items of active brands only). */
    @Query("select hmi from HubMenuItem hmi join fetch hmi.item i join fetch i.brand b where hmi.hub.hubId = :hubId "
            + "and hmi.available = true and i.status = com.saigonbite.ofdh.domain.RecordStatus.Active "
            + "and b.status = com.saigonbite.ofdh.domain.RecordStatus.Active order by b.name, i.nameEn")
    List<HubMenuItem> findAvailableByHub(@Param("hubId") Long hubId);

    @Query("select hmi from HubMenuItem hmi join fetch hmi.item i join fetch i.brand b where hmi.hub.hubId = :hubId "
            + "order by b.name, i.nameEn")
    List<HubMenuItem> findAllByHub(@Param("hubId") Long hubId);

    @Query("select hmi from HubMenuItem hmi join fetch hmi.hub where hmi.item.itemId = :itemId")
    List<HubMenuItem> findAllByItemId(@Param("itemId") Long itemId);
}
