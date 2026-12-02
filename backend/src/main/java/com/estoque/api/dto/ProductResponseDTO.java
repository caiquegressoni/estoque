package com.estoque.api.dto;

import java.math.BigDecimal;
import com.estoque.api.model.Product;

public record ProductResponseDTO(
    Long id, 
    String name, 
    String description, 
    BigDecimal price, 
    Integer quantity,
    Integer minQuantity,
    boolean isLowStock,
    String invoices,
    String observations,
    String category,
    String location
) {
    public ProductResponseDTO(Product product, Integer currentStock) {
        this(
            product.getId(), 
            product.getName(),
            product.getDescription(), 
            product.getPrice(), 
            currentStock,
            product.getMinQuantity() != null ? product.getMinQuantity() : 5,
            currentStock <= (product.getMinQuantity() != null ? product.getMinQuantity() : 5),
            product.getInvoices(),
            product.getObservations(),
            product.getCategory(),
            product.getLocation()
        );
    }
}
