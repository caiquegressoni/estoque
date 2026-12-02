package com.estoque.api.dto;

import com.estoque.api.model.enums.MaintenanceOutcome;

public record MaintenanceResolutionCommand(Long outgoingItemId, MaintenanceOutcome outcome,
                                           Integer quantity, String notes) {}
