package com.estoque.api.service;

import com.estoque.api.dto.*;
import com.estoque.api.model.*;
import com.estoque.api.model.enums.MaintenanceOutcome;
import com.estoque.api.repository.*;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class InvoiceInventoryService {
    private final IncomingInvoiceRepository incomingInvoiceRepository;
    private final IncomingInvoiceItemRepository incomingItemRepository;
    private final OutgoingInvoiceRepository outgoingInvoiceRepository;
    private final OutgoingInvoiceItemRepository outgoingItemRepository;
    private final MaintenanceResolutionRepository maintenanceResolutionRepository;
    private final ProductRepository productRepository;

    public InvoiceInventoryService(IncomingInvoiceRepository incomingInvoiceRepository,
                                   IncomingInvoiceItemRepository incomingItemRepository,
                                   OutgoingInvoiceRepository outgoingInvoiceRepository,
                                   OutgoingInvoiceItemRepository outgoingItemRepository,
                                   MaintenanceResolutionRepository maintenanceResolutionRepository,
                                   ProductRepository productRepository) {
        this.incomingInvoiceRepository = incomingInvoiceRepository;
        this.incomingItemRepository = incomingItemRepository;
        this.outgoingInvoiceRepository = outgoingInvoiceRepository;
        this.outgoingItemRepository = outgoingItemRepository;
        this.maintenanceResolutionRepository = maintenanceResolutionRepository;
        this.productRepository = productRepository;
    }

    private UserModel currentUser() {
        return (UserModel) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
    }

    @Transactional
    public Long registerIncomingInvoice(IncomingInvoiceCommand command) {
        UserModel user = currentUser();
        validateInvoice(command == null ? null : command.invoiceNumber(),
                command == null ? null : command.series(), command == null ? null : command.issuedAt());
        if (command.items() == null || command.items().isEmpty()) {
            throw new IllegalArgumentException("A nota de entrada precisa ter ao menos um item.");
        }

        IncomingInvoice invoice = new IncomingInvoice();
        invoice.setInvoiceNumber(command.invoiceNumber().trim());
        invoice.setSeries(command.series().trim());
        invoice.setIssuedAt(command.issuedAt());
        invoice.setSupplierName(clean(command.supplierName()));
        invoice.setTenant(user.getTenant());
        invoice.setCreatedBy(user);
        invoice = incomingInvoiceRepository.save(invoice);

        List<IncomingInvoiceItem> items = new ArrayList<>();
        for (IncomingInvoiceCommand.Item input : command.items()) {
            if (input == null || input.productId() == null || input.quantityReceived() == null
                    || input.quantityReceived() <= 0) {
                throw new IllegalArgumentException("Cada item precisa de produto e quantidade positiva.");
            }
            Product product = productRepository.findByIdAndTenant(input.productId(), user.getTenant())
                    .orElseThrow(() -> new IllegalArgumentException("Produto não encontrado nesta empresa."));
            IncomingInvoiceItem item = new IncomingInvoiceItem();
            item.setInvoice(invoice);
            item.setProduct(product);
            item.setProductDescriptionSnapshot(clean(input.description()) == null
                    ? product.getName() : input.description().trim());
            item.setQuantityReceived(input.quantityReceived());
            items.add(item);
        }
        incomingItemRepository.saveAll(items);
        return invoice.getId();
    }

    @Transactional
    public void completeMaterialRegistration(Long invoiceId) {
        UserModel user = currentUser();
        IncomingInvoice invoice = getIncomingInvoice(invoiceId, user);
        if (invoice.getMaterialRegisteredAt() != null) {
            throw new IllegalStateException("O Registro de Material já foi concluído.");
        }
        invoice.setMaterialRegisteredAt(LocalDateTime.now());
        invoice.setMaterialRegisteredBy(user);
    }

    @Transactional
    public void completeBookkeeping(Long invoiceId) {
        UserModel user = currentUser();
        IncomingInvoice invoice = getIncomingInvoice(invoiceId, user);
        if (invoice.getBookedAt() != null) {
            throw new IllegalStateException("A Escrituração já foi concluída.");
        }
        invoice.setBookedAt(LocalDateTime.now());
        invoice.setBookedBy(user);
    }

    @Transactional
    public Long registerOutgoingInvoice(OutgoingInvoiceCommand command) {
        UserModel user = currentUser();
        validateInvoice(command == null ? null : command.invoiceNumber(),
                command == null ? null : command.series(), command == null ? null : command.issuedAt());
        if (command.items() == null || command.items().isEmpty()) {
            throw new IllegalArgumentException("A nota de saída precisa ter ao menos um item.");
        }

        Map<Long, Integer> requested = new HashMap<>();
        for (OutgoingInvoiceCommand.Item item : command.items()) {
            if (item == null || item.sourceItemId() == null || item.quantity() == null || item.quantity() <= 0) {
                throw new IllegalArgumentException("Cada item precisa de origem e quantidade positiva.");
            }
            requested.merge(item.sourceItemId(), item.quantity(), Math::addExact);
        }

        // Ordenar os bloqueios reduz a chance de deadlock em saídas concorrentes.
        Map<Long, IncomingInvoiceItem> lockedSources = new LinkedHashMap<>();
        requested.keySet().stream().sorted().forEach(sourceId -> {
            IncomingInvoiceItem source = incomingItemRepository
                    .findForUpdateByIdAndTenantId(sourceId, user.getTenant().getId())
                    .orElseThrow(() -> new IllegalArgumentException("Item de origem não encontrado nesta empresa."));
            if (source.getInvoice().getMaterialRegisteredAt() == null || source.getInvoice().getBookedAt() == null) {
                throw new IllegalStateException("A nota de entrada precisa ter Registro de Material e Escrituração concluídos.");
            }
            long withdrawn = incomingItemRepository.sumAllocatedQuantity(sourceId);
            int remaining = source.getQuantityReceived() - Math.toIntExact(withdrawn);
            int quantity = requested.get(sourceId);
            if (quantity > remaining) {
                throw new IllegalStateException("Saldo insuficiente na nota de origem. Disponível: " + remaining + ".");
            }
            lockedSources.put(sourceId, source);
        });

        OutgoingInvoice invoice = new OutgoingInvoice();
        invoice.setInvoiceNumber(command.invoiceNumber().trim());
        invoice.setSeries(command.series().trim());
        invoice.setIssuedAt(command.issuedAt());
        invoice.setNotes(clean(command.notes()));
        invoice.setTenant(user.getTenant());
        invoice.setCreatedBy(user);
        invoice = outgoingInvoiceRepository.save(invoice);

        List<OutgoingInvoiceItem> items = new ArrayList<>();
        for (Map.Entry<Long, Integer> requestedItem : requested.entrySet()) {
            OutgoingInvoiceItem item = new OutgoingInvoiceItem();
            item.setInvoice(invoice);
            item.setSourceItem(lockedSources.get(requestedItem.getKey()));
            item.setQuantity(requestedItem.getValue());
            items.add(item);
        }
        outgoingItemRepository.saveAll(items);
        return invoice.getId();
    }

    @Transactional
    public Long recordMaintenanceResolution(MaintenanceResolutionCommand command) {
        UserModel user = currentUser();
        if (command == null || command.outgoingItemId() == null || command.outcome() == null
                || command.quantity() == null || command.quantity() <= 0) {
            throw new IllegalArgumentException("Informe item, desfecho e quantidade positiva.");
        }
        OutgoingInvoiceItem outgoingItem = outgoingItemRepository
                .findForUpdateByIdAndTenantId(command.outgoingItemId(), user.getTenant().getId())
                .orElseThrow(() -> new IllegalArgumentException("Item de saída não encontrado nesta empresa."));
        long alreadyResolved = outgoingItemRepository.sumResolvedQuantity(outgoingItem.getId());
        int pending = outgoingItem.getQuantity() - Math.toIntExact(alreadyResolved);
        if (command.quantity() > pending) {
            throw new IllegalStateException("Quantidade maior que o saldo em manutenção. Pendente: " + pending + ".");
        }

        MaintenanceResolution resolution = new MaintenanceResolution();
        resolution.setOutgoingItem(outgoingItem);
        resolution.setOutcome(command.outcome());
        resolution.setQuantity(command.quantity());
        resolution.setNotes(clean(command.notes()));
        resolution.setCreatedBy(user);
        return maintenanceResolutionRepository.save(resolution).getId();
    }

    @Transactional(readOnly = true)
    public List<IncomingItemBalanceDTO> listIncomingItemBalances() {
        Long tenantId = currentUser().getTenant().getId();
        return incomingItemRepository.findByInvoice_Tenant_Id(tenantId).stream()
                .map(item -> {
                    long withdrawn = incomingItemRepository.sumAllocatedQuantity(item.getId());
                    boolean released = item.getInvoice().getMaterialRegisteredAt() != null
                            && item.getInvoice().getBookedAt() != null;
                    return new IncomingItemBalanceDTO(item.getInvoice().getId(),
                            item.getInvoice().getInvoiceNumber(), item.getInvoice().getSeries(), item.getId(),
                            item.getProduct().getId(), item.getProductDescriptionSnapshot(),
                            item.getQuantityReceived(), Math.toIntExact(withdrawn),
                            released ? item.getQuantityReceived() - Math.toIntExact(withdrawn) : 0, released);
                }).toList();
    }

    @Transactional(readOnly = true)
    public List<IncomingInvoiceResponseDTO> listIncomingInvoices() {
        Long tenantId = currentUser().getTenant().getId();
        Map<Long, List<IncomingInvoiceItem>> itemsByInvoice = incomingItemRepository
                .findByInvoice_Tenant_Id(tenantId).stream()
                .collect(java.util.stream.Collectors.groupingBy(item -> item.getInvoice().getId()));

        return incomingInvoiceRepository.findByTenantIdOrderByIssuedAtDescIdDesc(tenantId).stream()
                .map(invoice -> new IncomingInvoiceResponseDTO(invoice.getId(), invoice.getInvoiceNumber(),
                        invoice.getSeries(), invoice.getIssuedAt(), invoice.getSupplierName(),
                        invoice.getMaterialRegisteredAt() != null, invoice.getBookedAt() != null,
                        itemsByInvoice.getOrDefault(invoice.getId(), List.of()).stream()
                                .map(item -> {
                                    int withdrawn = Math.toIntExact(incomingItemRepository.sumAllocatedQuantity(item.getId()));
                                    return new IncomingInvoiceResponseDTO.Item(item.getId(), item.getProduct().getId(),
                                            item.getProductDescriptionSnapshot(), item.getQuantityReceived(), withdrawn,
                                            item.getQuantityReceived() - withdrawn);
                                }).toList()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<OutgoingInvoiceResponseDTO> listOutgoingInvoices() {
        Long tenantId = currentUser().getTenant().getId();
        Map<Long, List<OutgoingInvoiceItem>> itemsByInvoice = outgoingItemRepository
                .findByInvoice_Tenant_Id(tenantId).stream()
                .collect(java.util.stream.Collectors.groupingBy(item -> item.getInvoice().getId()));
        Map<Long, List<MaintenanceResolution>> resolutionsByItem = maintenanceResolutionRepository
                .findByOutgoingItem_Invoice_Tenant_Id(tenantId).stream()
                .collect(java.util.stream.Collectors.groupingBy(item -> item.getOutgoingItem().getId()));

        return outgoingInvoiceRepository.findByTenantIdOrderByIssuedAtDescIdDesc(tenantId).stream()
                .map(invoice -> new OutgoingInvoiceResponseDTO(invoice.getId(), invoice.getInvoiceNumber(),
                        invoice.getSeries(), invoice.getIssuedAt(), invoice.getNotes(),
                        itemsByInvoice.getOrDefault(invoice.getId(), List.of()).stream()
                                .map(item -> {
                                    List<MaintenanceResolution> resolutions = resolutionsByItem
                                            .getOrDefault(item.getId(), List.of());
                                    int returned = sumOutcome(resolutions, MaintenanceOutcome.RETURNED_REPAIRED);
                                    int replaced = sumOutcome(resolutions, MaintenanceOutcome.REPLACED);
                                    int notReturning = sumOutcome(resolutions, MaintenanceOutcome.NOT_RETURNING);
                                    int inMaintenance = item.getQuantity() - returned - replaced - notReturning;
                                    IncomingInvoice source = item.getSourceItem().getInvoice();
                                    return new OutgoingInvoiceResponseDTO.Item(item.getId(),
                                            item.getSourceItem().getId(), source.getInvoiceNumber(), source.getSeries(),
                                            item.getSourceItem().getProduct().getId(),
                                            item.getSourceItem().getProductDescriptionSnapshot(), item.getQuantity(),
                                            inMaintenance, returned, replaced, notReturning);
                                }).toList()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<InventoryBalanceDTO> getProductBalances() {
        Long tenantId = currentUser().getTenant().getId();
        List<IncomingInvoiceItem> incomingItems = incomingItemRepository.findByInvoice_Tenant_Id(tenantId);
        List<OutgoingInvoiceItem> outgoingItems = outgoingItemRepository.findByInvoice_Tenant_Id(tenantId);
        List<MaintenanceResolution> resolutions = maintenanceResolutionRepository
                .findByOutgoingItem_Invoice_Tenant_Id(tenantId);

        Map<Long, Integer> pendingRelease = new HashMap<>();
        Map<Long, Integer> releasedInbound = new HashMap<>();
        Map<Long, Product> products = new HashMap<>();
        for (IncomingInvoiceItem item : incomingItems) {
            Long productId = item.getProduct().getId();
            products.putIfAbsent(productId, item.getProduct());
            boolean released = item.getInvoice().getMaterialRegisteredAt() != null
                    && item.getInvoice().getBookedAt() != null;
            (released ? releasedInbound : pendingRelease).merge(productId, item.getQuantityReceived(), Integer::sum);
        }

        Map<Long, Integer> sent = new HashMap<>();
        Map<Long, Integer> inMaintenance = new HashMap<>();
        Map<Long, Integer> repairedReturns = new HashMap<>();
        Map<Long, Integer> resolvedByOutgoingItem = new HashMap<>();
        for (MaintenanceResolution resolution : resolutions) {
            Long outgoingItemId = resolution.getOutgoingItem().getId();
            resolvedByOutgoingItem.merge(outgoingItemId, resolution.getQuantity(), Integer::sum);
            Long productId = resolution.getOutgoingItem().getSourceItem().getProduct().getId();
            if (resolution.getOutcome() == MaintenanceOutcome.RETURNED_REPAIRED) {
                repairedReturns.merge(productId, resolution.getQuantity(), Integer::sum);
            }
        }
        for (OutgoingInvoiceItem item : outgoingItems) {
            Long productId = item.getSourceItem().getProduct().getId();
            sent.merge(productId, item.getQuantity(), Integer::sum);
            int unresolved = item.getQuantity() - resolvedByOutgoingItem.getOrDefault(item.getId(), 0);
            inMaintenance.merge(productId, unresolved, Integer::sum);
        }

        return products.values().stream()
                .sorted(Comparator.comparing(Product::getName, String.CASE_INSENSITIVE_ORDER))
                .map(product -> {
                    Long id = product.getId();
                    int available = releasedInbound.getOrDefault(id, 0) - sent.getOrDefault(id, 0)
                            + repairedReturns.getOrDefault(id, 0);
                    int maintenance = inMaintenance.getOrDefault(id, 0);
                    int awaiting = pendingRelease.getOrDefault(id, 0);
                    return new InventoryBalanceDTO(id, product.getName(), awaiting,
                            available, maintenance, available + maintenance + awaiting);
                }).toList();
    }

    private IncomingInvoice getIncomingInvoice(Long invoiceId, UserModel user) {
        return incomingInvoiceRepository.findByIdAndTenantId(invoiceId, user.getTenant().getId())
                .orElseThrow(() -> new IllegalArgumentException("Nota de entrada não encontrada nesta empresa."));
    }

    private void validateInvoice(String number, String series, java.time.LocalDate issuedAt) {
        if (number == null || number.isBlank() || series == null || series.isBlank() || issuedAt == null) {
            throw new IllegalArgumentException("Número, série e data de emissão são obrigatórios.");
        }
    }

    private String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private int sumOutcome(List<MaintenanceResolution> resolutions, MaintenanceOutcome outcome) {
        return resolutions.stream().filter(resolution -> resolution.getOutcome() == outcome)
                .mapToInt(MaintenanceResolution::getQuantity).sum();
    }
}
