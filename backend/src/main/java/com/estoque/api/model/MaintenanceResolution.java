package com.estoque.api.model;

import com.estoque.api.model.enums.MaintenanceOutcome;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "maintenance_resolutions")
public class MaintenanceResolution {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "outgoing_item_id", nullable = false)
    private OutgoingInvoiceItem outgoingItem;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private MaintenanceOutcome outcome;

    @Column(nullable = false)
    private Integer quantity;

    @Column(length = 500)
    private String notes;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by_id", nullable = false)
    private UserModel createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() { createdAt = LocalDateTime.now(); }

    public Long getId() { return id; }
    public OutgoingInvoiceItem getOutgoingItem() { return outgoingItem; }
    public void setOutgoingItem(OutgoingInvoiceItem outgoingItem) { this.outgoingItem = outgoingItem; }
    public MaintenanceOutcome getOutcome() { return outcome; }
    public void setOutcome(MaintenanceOutcome outcome) { this.outcome = outcome; }
    public Integer getQuantity() { return quantity; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public UserModel getCreatedBy() { return createdBy; }
    public void setCreatedBy(UserModel createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
