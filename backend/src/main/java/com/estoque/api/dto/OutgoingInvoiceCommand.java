package com.estoque.api.dto;

import java.time.LocalDate;
import java.util.List;

public record OutgoingInvoiceCommand(String invoiceNumber, String series, LocalDate issuedAt,
                                     String notes, List<Item> items) {
    public record Item(Long sourceItemId, Integer quantity) {}
}
