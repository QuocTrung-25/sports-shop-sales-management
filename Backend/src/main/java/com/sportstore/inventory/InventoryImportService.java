package com.sportstore.inventory;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.sportstore.catalog.CatalogService;
import com.sportstore.catalog.ProductVariant;
import com.sportstore.config.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryImportService {

    private final InventoryImportRepository imports;
    private final InventoryService inventoryService;
    private final CatalogService catalogService;

    public InventoryImportService(InventoryImportRepository imports,
                                  InventoryService inventoryService,
                                  CatalogService catalogService) {
        this.imports = imports;
        this.inventoryService = inventoryService;
        this.catalogService = catalogService;
    }

    @Transactional(readOnly = true)
    public List<InventoryImport> listImports() {
        List<InventoryImport> list = imports.findAllByOrderByCreatedAtDesc();
        list.forEach(this::enrichImportVariantStocks);
        return list;
    }

    @Transactional(readOnly = true)
    public InventoryImport getImport(Long id) {
        InventoryImport receipt = imports.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy phiếu nhập với ID: " + id));
        enrichImportVariantStocks(receipt);
        return receipt;
    }

    @Transactional
    public InventoryImport createImport(ImportRequest request, String createdBy, String headerIdempotencyKey) {
        if (request == null || request.supplier() == null || request.supplier().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Nhà cung cấp là bắt buộc.");
        }
        if (request.items() == null || request.items().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Danh sách hàng nhập không được rỗng.");
        }

        String effectiveKey = (headerIdempotencyKey != null && !headerIdempotencyKey.isBlank())
                ? headerIdempotencyKey.trim()
                : (request.requestId() != null && !request.requestId().isBlank() ? request.requestId().trim() : null);

        if (effectiveKey != null && imports.findByIdempotencyKey(effectiveKey).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "Phiếu nhập này đã được xử lý trước đó (trùng mã yêu cầu).");
        }

        InventoryImport receipt = new InventoryImport();
        receipt.setImportCode("IMP-" + Instant.now().toEpochMilli() + "-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase());
        receipt.setSupplier(request.supplier().trim());
        receipt.setNote(request.note());
        receipt.setCreatedBy(createdBy != null ? createdBy : "admin");
        receipt.setIdempotencyKey(effectiveKey);

        BigDecimal totalCost = BigDecimal.ZERO;

        for (ImportItemRequest itemReq : request.items()) {
            if (itemReq.variantId() == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "variantId không được để trống.");
            }
            if (itemReq.quantity() <= 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Số lượng nhập phải lớn hơn 0.");
            }
            if (itemReq.unitCost() == null || itemReq.unitCost().compareTo(BigDecimal.ZERO) < 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Đơn giá nhập không được âm.");
            }

            ProductVariant updatedVariant = inventoryService.addStock(
                    itemReq.variantId(),
                    itemReq.quantity(),
                    "IMPORT:" + receipt.getImportCode()
            );

            BigDecimal subtotal = itemReq.unitCost().multiply(BigDecimal.valueOf(itemReq.quantity()));
            totalCost = totalCost.add(subtotal);

            InventoryImportItem item = new InventoryImportItem();
            item.setInventoryImport(receipt);
            item.setVariant(updatedVariant);
            item.setQuantity(itemReq.quantity());
            item.setUnitCost(itemReq.unitCost());
            item.setSubtotal(subtotal);
            receipt.getItems().add(item);
        }

        receipt.setTotalCost(totalCost);
        InventoryImport saved = imports.save(receipt);
        enrichImportVariantStocks(saved);
        return saved;
    }

    private void enrichImportVariantStocks(InventoryImport receipt) {
        if (receipt.getItems() == null) return;
        for (InventoryImportItem item : receipt.getItems()) {
            if (item.getVariant() != null) {
                item.getVariant().setStock(catalogService.readStockFromSalespoint(item.getVariant()));
            }
        }
    }

    public record ImportRequest(String supplier, String note, String requestId, List<ImportItemRequest> items) {}
    public record ImportItemRequest(Long variantId, int quantity, BigDecimal unitCost) {}
}
