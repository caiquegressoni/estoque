package com.estoque.api.dto;

public record InventoryBalanceDTO(Long productId, String productName, Integer awaitingRelease,
                                  Integer available, Integer inMaintenance, Integer totalControlled) {}
