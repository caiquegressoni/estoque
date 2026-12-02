package com.estoque.api.model;

import jakarta.persistence.*;

@Entity
@Table(name = "incoming_invoice_items")
public class IncomingInvoiceItem {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "incoming_invoice_id", nullable = false)
    private IncomingInvoice invoice;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(name = "product_description_snapshot", nullable = false, length = 240)
    private String productDescriptionSnapshot;

    @Column(name = "quantity_received", nullable = false)
    private Integer quantityReceived;

    public Long getId() { return id; }
    public IncomingInvoice getInvoice() { return invoice; }
    public void setInvoice(IncomingInvoice invoice) { this.invoice = invoice; }
    public Product getProduct() { return product; }
    public void setProduct(Product product) { this.product = product; }
    public String getProductDescriptionSnapshot() { return productDescriptionSnapshot; }
    public void setProductDescriptionSnapshot(String value) { this.productDescriptionSnapshot = value; }
    public Integer getQuantityReceived() { return quantityReceived; }
    public void setQuantityReceived(Integer quantityReceived) { this.quantityReceived = quantityReceived; }
}
