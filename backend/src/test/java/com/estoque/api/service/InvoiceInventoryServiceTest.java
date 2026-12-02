package com.estoque.api.service;

import com.estoque.api.dto.IncomingItemBalanceDTO;
import com.estoque.api.dto.MaintenanceResolutionCommand;
import com.estoque.api.dto.OutgoingInvoiceCommand;
import com.estoque.api.dto.InventoryBalanceDTO;
import com.estoque.api.model.*;
import com.estoque.api.model.enums.MaintenanceOutcome;
import com.estoque.api.repository.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InvoiceInventoryServiceTest {

    private static final Long TENANT_ID = 42L;
    private static final Long SOURCE_ITEM_ID = 100L;
    private static final Long OUTGOING_ITEM_ID = 200L;
    private static final LocalDateTime COMPLETED_AT = LocalDateTime.of(2026, 11, 30, 10, 0);

    @Mock private IncomingInvoiceRepository incomingInvoiceRepository;
    @Mock private IncomingInvoiceItemRepository incomingItemRepository;
    @Mock private OutgoingInvoiceRepository outgoingInvoiceRepository;
    @Mock private OutgoingInvoiceItemRepository outgoingItemRepository;
    @Mock private MaintenanceResolutionRepository maintenanceResolutionRepository;
    @Mock private ProductRepository productRepository;

    private InvoiceInventoryService service;
    private UserModel currentUser;

    @BeforeEach
    void setUp() {
        service = new InvoiceInventoryService(incomingInvoiceRepository, incomingItemRepository,
                outgoingInvoiceRepository, outgoingItemRepository, maintenanceResolutionRepository,
                productRepository);

        Tenant tenant = mock(Tenant.class);
        when(tenant.getId()).thenReturn(TENANT_ID);
        currentUser = mock(UserModel.class);
        when(currentUser.getTenant()).thenReturn(tenant);

        Authentication authentication = mock(Authentication.class);
        when(authentication.getPrincipal()).thenReturn(currentUser);
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void blocksWithdrawalWhenMaterialRegistrationIsPending() {
        IncomingInvoice invoice = incomingInvoice(COMPLETED_AT, null);
        assertWithdrawalBlocked(invoice, "Registro de Material");
    }

    @Test
    void blocksWithdrawalWhenBookkeepingIsPending() {
        IncomingInvoice invoice = incomingInvoice(null, COMPLETED_AT);
        assertWithdrawalBlocked(invoice, "Escrituração");
    }

    @Test
    void allowsPartialWithdrawalWithoutExceedingTheSourceBalance() {
        IncomingInvoice sourceInvoice = incomingInvoice(COMPLETED_AT, COMPLETED_AT);
        IncomingInvoiceItem sourceItem = incomingItem(sourceInvoice, 5);
        OutgoingInvoice savedInvoice = mock(OutgoingInvoice.class);
        when(savedInvoice.getId()).thenReturn(300L);
        when(incomingItemRepository.findForUpdateByIdAndTenantId(SOURCE_ITEM_ID, TENANT_ID))
                .thenReturn(Optional.of(sourceItem));
        when(incomingItemRepository.sumAllocatedQuantity(SOURCE_ITEM_ID)).thenReturn(3L);
        when(outgoingInvoiceRepository.save(any(OutgoingInvoice.class))).thenReturn(savedInvoice);

        Long createdId = service.registerOutgoingInvoice(outgoingCommand(SOURCE_ITEM_ID, 1));

        assertEquals(300L, createdId);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Iterable<OutgoingInvoiceItem>> itemsCaptor =
                (ArgumentCaptor<Iterable<OutgoingInvoiceItem>>) (ArgumentCaptor<?>) ArgumentCaptor.forClass(Iterable.class);
        verify(outgoingItemRepository).saveAll(itemsCaptor.capture());
        OutgoingInvoiceItem createdItem = itemsCaptor.getValue().iterator().next();
        assertEquals(sourceItem, createdItem.getSourceItem());
        assertEquals(1, createdItem.getQuantity());
    }

    @Test
    void rejectsWithdrawalAboveRemainingQuantity() {
        IncomingInvoice invoice = incomingInvoice(COMPLETED_AT, COMPLETED_AT);
        IncomingInvoiceItem sourceItem = incomingItem(invoice, 5);
        when(incomingItemRepository.findForUpdateByIdAndTenantId(SOURCE_ITEM_ID, TENANT_ID))
                .thenReturn(Optional.of(sourceItem));
        when(incomingItemRepository.sumAllocatedQuantity(SOURCE_ITEM_ID)).thenReturn(4L);

        assertThrows(IllegalStateException.class,
                () -> service.registerOutgoingInvoice(outgoingCommand(SOURCE_ITEM_ID, 2)));

        verify(outgoingInvoiceRepository, never()).save(any(OutgoingInvoice.class));
    }

    @Test
    void partialRepairedReturnRestoresAvailableStockButNotTheSourceInvoiceBalance() {
        Product product = mock(Product.class);
        when(product.getId()).thenReturn(7L);
        when(product.getName()).thenReturn("Mouse");
        IncomingInvoice invoice = incomingInvoice(COMPLETED_AT, COMPLETED_AT);
        IncomingInvoiceItem sourceItem = incomingItem(invoice, 5);
        when(sourceItem.getProduct()).thenReturn(product);

        OutgoingInvoiceItem outgoingItem = mock(OutgoingInvoiceItem.class);
        when(outgoingItem.getId()).thenReturn(OUTGOING_ITEM_ID);
        when(outgoingItem.getQuantity()).thenReturn(3);
        when(outgoingItem.getSourceItem()).thenReturn(sourceItem);

        MaintenanceResolution repaired = mock(MaintenanceResolution.class);
        when(repaired.getOutgoingItem()).thenReturn(outgoingItem);
        when(repaired.getOutcome()).thenReturn(MaintenanceOutcome.RETURNED_REPAIRED);
        when(repaired.getQuantity()).thenReturn(1);

        when(incomingItemRepository.findByInvoice_Tenant_Id(TENANT_ID)).thenReturn(List.of(sourceItem));
        when(incomingItemRepository.sumAllocatedQuantity(SOURCE_ITEM_ID)).thenReturn(3L);
        when(outgoingItemRepository.findByInvoice_Tenant_Id(TENANT_ID)).thenReturn(List.of(outgoingItem));
        when(maintenanceResolutionRepository.findByOutgoingItem_Invoice_Tenant_Id(TENANT_ID))
                .thenReturn(List.of(repaired));

        InventoryBalanceDTO balance = service.getProductBalances().getFirst();
        IncomingItemBalanceDTO sourceBalance = service.listIncomingItemBalances().getFirst();

        assertEquals(3, balance.available());
        assertEquals(2, balance.inMaintenance());
        assertEquals(5, balance.totalControlled());
        assertEquals(3, sourceBalance.quantityWithdrawn());
        assertEquals(2, sourceBalance.quantityAvailable());
    }

    @Test
    void rejectsMaintenanceResolutionAboveOutstandingQuantity() {
        OutgoingInvoiceItem outgoingItem = mock(OutgoingInvoiceItem.class);
        when(outgoingItem.getId()).thenReturn(OUTGOING_ITEM_ID);
        when(outgoingItem.getQuantity()).thenReturn(3);
        when(outgoingItemRepository.findForUpdateByIdAndTenantId(OUTGOING_ITEM_ID, TENANT_ID))
                .thenReturn(Optional.of(outgoingItem));
        when(outgoingItemRepository.sumResolvedQuantity(OUTGOING_ITEM_ID)).thenReturn(2L);

        assertThrows(IllegalStateException.class, () -> service.recordMaintenanceResolution(
                new MaintenanceResolutionCommand(OUTGOING_ITEM_ID, MaintenanceOutcome.RETURNED_REPAIRED, 2, null)));

        verify(maintenanceResolutionRepository, never()).save(any(MaintenanceResolution.class));
    }

    private void assertWithdrawalBlocked(IncomingInvoice invoice, String missingStage) {
        IncomingInvoiceItem sourceItem = incomingItem(invoice, 5);
        when(incomingItemRepository.findForUpdateByIdAndTenantId(SOURCE_ITEM_ID, TENANT_ID))
                .thenReturn(Optional.of(sourceItem));

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> service.registerOutgoingInvoice(outgoingCommand(SOURCE_ITEM_ID, 1)));

        org.junit.jupiter.api.Assertions.assertTrue(error.getMessage().contains(missingStage));
        verify(outgoingInvoiceRepository, never()).save(any(OutgoingInvoice.class));
    }

    private IncomingInvoice incomingInvoice(LocalDateTime registeredAt, LocalDateTime bookedAt) {
        IncomingInvoice invoice = mock(IncomingInvoice.class);
        lenient().when(invoice.getMaterialRegisteredAt()).thenReturn(registeredAt);
        lenient().when(invoice.getBookedAt()).thenReturn(bookedAt);
        return invoice;
    }

    private IncomingInvoiceItem incomingItem(IncomingInvoice invoice, int quantityReceived) {
        IncomingInvoiceItem item = mock(IncomingInvoiceItem.class);
        lenient().when(item.getId()).thenReturn(SOURCE_ITEM_ID);
        lenient().when(item.getInvoice()).thenReturn(invoice);
        lenient().when(item.getQuantityReceived()).thenReturn(quantityReceived);
        return item;
    }

    private OutgoingInvoiceCommand outgoingCommand(Long sourceItemId, int quantity) {
        return new OutgoingInvoiceCommand("2222", "1", LocalDate.now(), null,
                List.of(new OutgoingInvoiceCommand.Item(sourceItemId, quantity)));
    }
}
