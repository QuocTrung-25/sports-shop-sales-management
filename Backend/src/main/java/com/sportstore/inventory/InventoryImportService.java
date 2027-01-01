package com.sportstore.inventory;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import com.sportstore.catalog.CatalogService;
import com.sportstore.catalog.ProductVariant;
import com.sportstore.catalog.Sport;
import com.sportstore.catalog.SportProduct;
import com.sportstore.catalog.SportRepository;
import com.sportstore.config.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryImportService {

    private final InventoryImportRepository imports;
    private final InventoryService inventoryService;
    private final CatalogService catalogService;
    private final SportRepository sports;
    private final InventorySupplierRepository suppliers;
    private final SupplierProductRepository supplierProducts;

    public InventoryImportService(InventoryImportRepository imports,
                                  InventoryService inventoryService,
                                  CatalogService catalogService,
                                  SportRepository sports,
                                  InventorySupplierRepository suppliers,
                                  SupplierProductRepository supplierProducts) {
        this.imports = imports;
        this.inventoryService = inventoryService;
        this.catalogService = catalogService;
        this.sports = sports;
        this.suppliers = suppliers;
        this.supplierProducts = supplierProducts;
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

    @Transactional(readOnly = true)
    public List<String> listSuppliers() {
        return imports.findDistinctSupplierNames();
    }

    @Transactional
    public InventoryImport createImport(
            ImportRequest request, Long createdById, String createdByName, String headerIdempotencyKey) {
        if (request == null || (request.supplierId() == null
                && (request.supplier() == null || request.supplier().trim().isEmpty()))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Nhà cung cấp là bắt buộc.");
        }
        if (request.items() == null || request.items().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Danh sách hàng nhập không được rỗng.");
        }

        String effectiveKey = (headerIdempotencyKey != null && !headerIdempotencyKey.isBlank())
                ? headerIdempotencyKey.trim()
                : (request.requestId() != null && !request.requestId().isBlank() ? request.requestId().trim() : null);
        if (effectiveKey != null && effectiveKey.length() > 100) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Idempotency-Key không được dài quá 100 ký tự.");
        }

        if (effectiveKey != null && imports.findByIdempotencyKey(effectiveKey).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "Phiếu nhập này đã được xử lý trước đó (trùng mã yêu cầu).");
        }

        InventoryImport receipt = new InventoryImport();
        receipt.setImportCode("IMP-" + Instant.now().toEpochMilli() + "-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase());
        InventorySupplier supplier = resolveSupplier(request);
        receipt.setSupplier(supplier.getName());
        receipt.setSupplierRecord(supplier);
        receipt.setNote(request.note());
        if (createdById == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Không xác định được tài khoản lập phiếu.");
        }
        receipt.setCreatedById(createdById);
        receipt.setCreatedByName(createdByName);
        receipt.setIdempotencyKey(effectiveKey);

        BigDecimal totalCost = BigDecimal.ZERO;

        for (ImportItemRequest itemReq : request.items()) {
            if (itemReq == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Chi tiết hàng nhập không hợp lệ.");
            }
            if (itemReq.quantity() <= 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Số lượng nhập phải lớn hơn 0.");
            }
            if (itemReq.unitCost() == null || itemReq.unitCost().compareTo(BigDecimal.ZERO) < 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Đơn giá nhập không được âm.");
            }

            ImportMode mode = itemReq.mode() != null ? itemReq.mode() : ImportMode.EXISTING;
            ProductVariant updatedVariant = switch (mode) {
                case EXISTING -> addToExistingVariant(itemReq, receipt);
                case NEW -> createNewVariant(itemReq, receipt);
            };
            linkSupplierProduct(supplier, updatedVariant);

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

    private InventorySupplier resolveSupplier(ImportRequest request) {
        if (request.supplierId() != null) {
            return suppliers.findById(request.supplierId())
                    .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Nhà cung cấp đã chọn không tồn tại."));
        }

        String name = request.supplier().trim();
        if (name.length() > 200) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Tên nhà cung cấp không được dài quá 200 ký tự.");
        }
        return suppliers.findByNameIgnoreCase(name).orElseGet(() -> {
            InventorySupplier supplier = new InventorySupplier();
            supplier.setName(name);
            return suppliers.save(supplier);
        });
    }

    private void linkSupplierProduct(InventorySupplier supplier, ProductVariant variant) {
        Long productId = variant.getProduct().getId();
        if (supplierProducts.existsBySupplier_IdAndProduct_Id(supplier.getId(), productId)) return;
        SupplierProduct link = new SupplierProduct();
        link.setSupplier(supplier);
        link.setProduct(variant.getProduct());
        supplierProducts.save(link);
    }

    private void enrichImportVariantStocks(InventoryImport receipt) {
        if (receipt.getItems() == null) return;
        for (InventoryImportItem item : receipt.getItems()) {
            if (item.getVariant() != null) {
                item.getVariant().setStock(inventoryService.getStock(item.getVariant().getId()));
            }
        }
    }

    private ProductVariant addToExistingVariant(ImportItemRequest itemReq, InventoryImport receipt) {
        if (itemReq.variantId() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "variantId không được để trống ở chế độ chọn hàng có sẵn.");
        }
        return inventoryService.addStock(
                itemReq.variantId(),
                itemReq.quantity(),
                "IMPORT:" + receipt.getImportCode());
    }

    private ProductVariant createNewVariant(ImportItemRequest itemReq, InventoryImport receipt) {
        NewProductRequest details = itemReq.newProduct();
        if (details == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Thông tin sản phẩm mới không được để trống.");
        }
        if (details.name() == null || details.name().trim().isEmpty() || details.name().trim().length() > 200) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Tên sản phẩm mới là bắt buộc và tối đa 200 ký tự.");
        }
        if (details.brand() == null || details.brand().trim().isEmpty() || details.brand().trim().length() > 100) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Thương hiệu là bắt buộc và tối đa 100 ký tự.");
        }
        if (details.sportId() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Môn thể thao là bắt buộc.");
        }
        if (details.category() == null || details.category().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Loại sản phẩm là bắt buộc.");
        }
        if (details.basePrice() == null || details.basePrice().compareTo(BigDecimal.ZERO) < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Giá bán cơ bản không được để trống hoặc âm.");
        }
        if (details.sizeLabel() == null || details.sizeLabel().trim().isEmpty()
                || details.sizeLabel().trim().length() > 30) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Kích cỡ là bắt buộc và tối đa 30 ký tự.");
        }
        int threshold = details.minStockThreshold() != null ? details.minStockThreshold() : 5;
        if (threshold < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Ngưỡng cảnh báo tồn kho không được âm.");
        }

        Sport sport = sports.findById(details.sportId())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Môn thể thao đã chọn không tồn tại."));
        SportProduct product = new SportProduct();
        product.setName(details.name().trim());
        product.setBrand(details.brand().trim());
        product.setSport(sport.getName());
        product.setType(details.category().trim().toUpperCase(Locale.ROOT));
        product.setBasePrice(details.basePrice());
        product.setImageUrl(details.imageUrl());

        ProductVariant variant = new ProductVariant();
        variant.setSizeLabel(details.sizeLabel().trim());
        variant.setPriceOverride(null);
        variant.setStock(0);
        product.setVariants(new ArrayList<>(List.of(variant)));

        SportProduct createdProduct = catalogService.createProduct(product);
        ProductVariant createdVariant = createdProduct.getVariants().get(0);
        inventoryService.setMinStockThreshold(createdVariant.getId(), threshold);
        return inventoryService.addStock(
                createdVariant.getId(),
                itemReq.quantity(),
                "IMPORT:" + receipt.getImportCode());
    }

    public enum ImportMode {
        EXISTING, NEW
    }

    public record ImportRequest(Long supplierId, String supplier, String note, String requestId, List<ImportItemRequest> items) {
        public ImportRequest(String supplier, String note, String requestId, List<ImportItemRequest> items) {
            this(null, supplier, note, requestId, items);
        }
    }

    public record ImportItemRequest(
            Long variantId,
            int quantity,
            BigDecimal unitCost,
            ImportMode mode,
            NewProductRequest newProduct) {
        public ImportItemRequest(Long variantId, int quantity, BigDecimal unitCost) {
            this(variantId, quantity, unitCost, ImportMode.EXISTING, null);
        }
    }

    public record NewProductRequest(
            String name,
            String brand,
            Long sportId,
            String category,
            BigDecimal basePrice,
            String sizeLabel,
            BigDecimal priceOverride,
            Integer minStockThreshold,
            String imageUrl) {}
}
