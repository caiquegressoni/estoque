package com.estoque.api.repository;

import com.estoque.api.model.OutgoingInvoiceItem;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface OutgoingInvoiceItemRepository extends JpaRepository<OutgoingInvoiceItem, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select item from OutgoingInvoiceItem item join fetch item.invoice invoice " +
            "where item.id = :itemId and invoice.tenant.id = :tenantId")
    Optional<OutgoingInvoiceItem> findForUpdateByIdAndTenantId(@Param("itemId") Long itemId,
                                                               @Param("tenantId") Long tenantId);

    List<OutgoingInvoiceItem> findByInvoice_Tenant_Id(Long tenantId);

    @Query("select coalesce(sum(resolution.quantity), 0) from MaintenanceResolution resolution " +
            "where resolution.outgoingItem.id = :outgoingItemId")
    Long sumResolvedQuantity(@Param("outgoingItemId") Long outgoingItemId);
}
