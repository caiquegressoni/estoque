package com.estoque.api.controller;

import com.estoque.api.dto.*;
import com.estoque.api.service.InvoiceInventoryService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/inventory")
public class InvoiceInventoryController {
    private final InvoiceInventoryService inventoryService;

    public InvoiceInventoryController(InvoiceInventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @GetMapping("/balances")
    public List<InventoryBalanceDTO> balances() { return inventoryService.getProductBalances(); }

    @GetMapping("/incoming-items")
    public List<IncomingItemBalanceDTO> incomingItemBalances() {
        return inventoryService.listIncomingItemBalances();
    }

    @GetMapping("/incoming-invoices")
    public List<IncomingInvoiceResponseDTO> incomingInvoices() {
        return inventoryService.listIncomingInvoices();
    }

    @PostMapping("/incoming-invoices")
    public ResponseEntity<CreatedRecordDTO> createIncoming(@RequestBody IncomingInvoiceCommand command) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new CreatedRecordDTO(inventoryService.registerIncomingInvoice(command)));
    }

    @PutMapping("/incoming-invoices/{id}/material-registration")
    public ResponseEntity<Void> completeMaterialRegistration(@PathVariable Long id) {
        inventoryService.completeMaterialRegistration(id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/incoming-invoices/{id}/bookkeeping")
    public ResponseEntity<Void> completeBookkeeping(@PathVariable Long id) {
        inventoryService.completeBookkeeping(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/outgoing-invoices")
    public List<OutgoingInvoiceResponseDTO> outgoingInvoices() {
        return inventoryService.listOutgoingInvoices();
    }

    @PostMapping("/outgoing-invoices")
    public ResponseEntity<CreatedRecordDTO> createOutgoing(@RequestBody OutgoingInvoiceCommand command) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new CreatedRecordDTO(inventoryService.registerOutgoingInvoice(command)));
    }

    @PostMapping("/maintenance-resolutions")
    public ResponseEntity<CreatedRecordDTO> resolveMaintenance(@RequestBody MaintenanceResolutionCommand command) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new CreatedRecordDTO(inventoryService.recordMaintenanceResolution(command)));
    }

    public record CreatedRecordDTO(Long id) {}
}
