package com.estoque.api.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "incoming_invoices", uniqueConstraints = @UniqueConstraint(
        name = "uk_incoming_invoice_tenant_number_series",
        columnNames = {"tenant_id", "invoice_number", "series"}))
public class IncomingInvoice {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "invoice_number", nullable = false, length = 60)
    private String invoiceNumber;

    @Column(nullable = false, length = 30)
    private String series;

    @Column(name = "issued_at", nullable = false)
    private LocalDate issuedAt;

    @Column(name = "supplier_name", length = 180)
    private String supplierName;

    @Column(name = "material_registered_at")
    private LocalDateTime materialRegisteredAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "material_registered_by_id")
    private UserModel materialRegisteredBy;

    @Column(name = "booked_at")
    private LocalDateTime bookedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "booked_by_id")
    private UserModel bookedBy;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by_id", nullable = false)
    private UserModel createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() { createdAt = LocalDateTime.now(); }

    public Long getId() { return id; }
    public String getInvoiceNumber() { return invoiceNumber; }
    public void setInvoiceNumber(String invoiceNumber) { this.invoiceNumber = invoiceNumber; }
    public String getSeries() { return series; }
    public void setSeries(String series) { this.series = series; }
    public LocalDate getIssuedAt() { return issuedAt; }
    public void setIssuedAt(LocalDate issuedAt) { this.issuedAt = issuedAt; }
    public String getSupplierName() { return supplierName; }
    public void setSupplierName(String supplierName) { this.supplierName = supplierName; }
    public LocalDateTime getMaterialRegisteredAt() { return materialRegisteredAt; }
    public void setMaterialRegisteredAt(LocalDateTime value) { this.materialRegisteredAt = value; }
    public UserModel getMaterialRegisteredBy() { return materialRegisteredBy; }
    public void setMaterialRegisteredBy(UserModel value) { this.materialRegisteredBy = value; }
    public LocalDateTime getBookedAt() { return bookedAt; }
    public void setBookedAt(LocalDateTime value) { this.bookedAt = value; }
    public UserModel getBookedBy() { return bookedBy; }
    public void setBookedBy(UserModel value) { this.bookedBy = value; }
    public Tenant getTenant() { return tenant; }
    public void setTenant(Tenant tenant) { this.tenant = tenant; }
    public UserModel getCreatedBy() { return createdBy; }
    public void setCreatedBy(UserModel createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
