package com.estoque.api.dto;

import java.time.LocalDate;
import java.util.List;

public record OutgoingInvoiceResponseDTO(Long id, String invoiceNumber, String series, LocalDate issuedAt,
                                         String notes, List<Item> items) {
    public record Item(Long id, Long sourceItemId, String sourceInvoiceNumber, String sourceSeries,
                       Long productId, String productName, Integer quantity, Integer inMaintenance,
                       Integer returnedRepaired, Integer replaced, Integer notReturning) {}
}
