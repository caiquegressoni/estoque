package com.estoque.api.dto;

import java.time.LocalDate;
import java.util.List;

public record IncomingInvoiceCommand(String invoiceNumber, String series, LocalDate issuedAt,
                                     String supplierName, List<Item> items) {
    public record Item(Long productId, String description, Integer quantityReceived) {}
}
