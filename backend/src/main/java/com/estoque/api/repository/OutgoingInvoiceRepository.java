package com.estoque.api.repository;

import com.estoque.api.model.OutgoingInvoice;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface OutgoingInvoiceRepository extends JpaRepository<OutgoingInvoice, Long> {
    List<OutgoingInvoice> findByTenantIdOrderByIssuedAtDescIdDesc(Long tenantId);
}
