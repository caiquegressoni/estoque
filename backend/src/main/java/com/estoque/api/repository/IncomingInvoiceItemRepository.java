package com.estoque.api.repository;

import com.estoque.api.model.IncomingInvoiceItem;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface IncomingInvoiceItemRepository extends JpaRepository<IncomingInvoiceItem, Long> {
    boolean existsByProductId(Long productId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select item from IncomingInvoiceItem item join fetch item.invoice invoice " +
            "where item.id = :itemId and invoice.tenant.id = :tenantId")
    Optional<IncomingInvoiceItem> findForUpdateByIdAndTenantId(@Param("itemId") Long itemId,
                                                               @Param("tenantId") Long tenantId);

    List<IncomingInvoiceItem> findByInvoice_Tenant_Id(Long tenantId);

    @Query("select coalesce(sum(outItem.quantity), 0) from OutgoingInvoiceItem outItem " +
            "where outItem.sourceItem.id = :sourceItemId")
    Long sumAllocatedQuantity(@Param("sourceItemId") Long sourceItemId);
}
