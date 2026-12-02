package com.estoque.api.repository;

import com.estoque.api.model.IncomingInvoice;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface IncomingInvoiceRepository extends JpaRepository<IncomingInvoice, Long> {
    Optional<IncomingInvoice> findByIdAndTenantId(Long id, Long tenantId);
    List<IncomingInvoice> findByTenantIdOrderByIssuedAtDescIdDesc(Long tenantId);
}
