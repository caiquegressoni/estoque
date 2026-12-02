package com.estoque.api.repository;

import com.estoque.api.model.MaintenanceResolution;
import com.estoque.api.model.enums.MaintenanceOutcome;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface MaintenanceResolutionRepository extends JpaRepository<MaintenanceResolution, Long> {
    List<MaintenanceResolution> findByOutgoingItem_Invoice_Tenant_Id(Long tenantId);

    @Query("select coalesce(sum(resolution.quantity), 0) from MaintenanceResolution resolution " +
            "where resolution.outgoingItem.sourceItem.product.id = :productId " +
            "and resolution.outcome = :outcome")
    Long sumQuantityByProductAndOutcome(@Param("productId") Long productId,
                                        @Param("outcome") MaintenanceOutcome outcome);
}
