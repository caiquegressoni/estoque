package com.estoque.api.dto;

public record IncomingItemBalanceDTO(Long incomingInvoiceId, String invoiceNumber, String series,
                                     Long itemId, Long productId, String productName,
                                     Integer quantityReceived, Integer quantityWithdrawn,
                                     Integer quantityAvailable, boolean releasedForWithdrawal) {}
