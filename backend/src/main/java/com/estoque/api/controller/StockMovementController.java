package com.estoque.api.controller;

import com.estoque.api.dto.StockMovementResponseDTO;
import com.estoque.api.service.StockMovementService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/stock-movements")
public class StockMovementController {

    @Autowired
    private StockMovementService movementService;

    @PostMapping
    public ResponseEntity<java.util.Map<String, String>> createMovement() {
        return ResponseEntity.status(HttpStatus.GONE).body(java.util.Map.of(
                "message", "Movimentações manuais foram desativadas. Registre entradas e saídas pelas notas fiscais."));
    }

    @GetMapping
    public ResponseEntity<List<StockMovementResponseDTO>> listMovements() {
        return ResponseEntity.ok(movementService.listMovements());
    }
}
