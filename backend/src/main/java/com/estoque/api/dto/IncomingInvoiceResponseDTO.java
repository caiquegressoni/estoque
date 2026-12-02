package com.estoque.api.dto;

import java.time.LocalDate;
import java.util.List;

public record IncomingInvoiceResponseDTO(Long id, String invoiceNumber, String series, LocalDate issuedAt,
                                         String supplierName, boolean materialRegistered, boolean booked,
                                         List<Item> items) {
    public record Item(Long id, Long productId, String productName, Integer received,
                       Integer withdrawn, Integer remaining) {}
}
