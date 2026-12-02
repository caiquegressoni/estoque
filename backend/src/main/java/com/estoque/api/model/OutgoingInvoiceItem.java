package com.estoque.api.model;

import jakarta.persistence.*;

@Entity
@Table(name = "outgoing_invoice_items")
public class OutgoingInvoiceItem {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "outgoing_invoice_id", nullable = false)
    private OutgoingInvoice invoice;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "source_item_id", nullable = false)
    private IncomingInvoiceItem sourceItem;

    @Column(nullable = false)
    private Integer quantity;

    public Long getId() { return id; }
    public OutgoingInvoice getInvoice() { return invoice; }
    public void setInvoice(OutgoingInvoice invoice) { this.invoice = invoice; }
    public IncomingInvoiceItem getSourceItem() { return sourceItem; }
    public void setSourceItem(IncomingInvoiceItem sourceItem) { this.sourceItem = sourceItem; }
    public Integer getQuantity() { return quantity; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }
}
