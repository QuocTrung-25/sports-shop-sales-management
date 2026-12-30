package com.sportstore.inventory;

import java.math.BigDecimal;
import java.util.List;

import com.sportstore.catalog.ProductVariant;
import com.sportstore.catalog.SportProduct;
import com.sportstore.catalog.SportProductRepository;
import com.sportstore.config.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventorySupplierService {

    private final InventorySupplierRepository suppliers;
    private final SupplierProductRepository supplierProducts;
    private final SportProductRepository products;
    private final InventoryService inventory;

    public InventorySupplierService(
            InventorySupplierRepository suppliers,
            SupplierProductRepository supplierProducts,
            SportProductRepository products,
            InventoryService inventory) {
        this.suppliers = suppliers;
        this.supplierProducts = supplierProducts;
        this.products = products;
        this.inventory = inventory;
    }

    @Transactional
    public List<SupplierResponse> listSuppliers() {
        return suppliers.findAllByOrderByNameAsc().stream().map(SupplierResponse::from).toList();
    }

    @Transactional
    public SupplierResponse createSupplier(SupplierRequest request) {
        if (request == null || request.name() == null || request.name().trim().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Tên nhà cung cấp là bắt buộc.");
        }
        String name = request.name().trim();
        if (name.length() > 200) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Tên nhà cung cấp không được dài quá 200 ký tự.");
        }
        if (suppliers.findByNameIgnoreCase(name).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "Nhà cung cấp này đã tồn tại.");
        }

        InventorySupplier supplier = new InventorySupplier();
        supplier.setName(name);
        supplier.setPhone(trimToNull(request.phone()));
        supplier.setEmail(trimToNull(request.email()));
        supplier.setAddress(trimToNull(request.address()));
        validateOptionalLength(supplier.getPhone(), 30, "Số điện thoại");
        validateOptionalLength(supplier.getEmail(), 150, "Email");
        validateOptionalLength(supplier.getAddress(), 500, "Địa chỉ");
        return SupplierResponse.from(suppliers.save(supplier));
    }

    @Transactional
    public List<SupplierProductOption> getSupplierProducts(Long supplierId) {
        requireSupplier(supplierId);
        return supplierProducts.findActiveProductsBySupplierId(supplierId).stream()
                .map(product -> new SupplierProductOption(
                        product.getId(),
                        product.getName(),
                        product.getBrand(),
                        inventory.getProductInventory(product.getId()).stream()
                                .map(VariantOption::from)
                                .toList()))
                .toList();
    }

    @Transactional
    public List<ProductOption> getAvailableProducts() {
        return products.findAllByActiveTrueOrderByNameAsc().stream()
                .map(product -> new ProductOption(product.getId(), product.getName(), product.getBrand()))
                .toList();
    }

    @Transactional
    public void addProduct(Long supplierId, Long productId) {
        InventorySupplier supplier = requireSupplier(supplierId);
        SportProduct product = products.findById(productId)
                .filter(SportProduct::isActive)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy sản phẩm đang kinh doanh."));
        if (supplierProducts.existsBySupplier_IdAndProduct_Id(supplierId, productId)) return;

        SupplierProduct link = new SupplierProduct();
        link.setSupplier(supplier);
        link.setProduct(product);
        supplierProducts.save(link);
    }

    private InventorySupplier requireSupplier(Long supplierId) {
        return suppliers.findById(supplierId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy nhà cung cấp."));
    }

    private static String trimToNull(String value) {
        if (value == null || value.trim().isEmpty()) return null;
        return value.trim();
    }

    private static void validateOptionalLength(String value, int maxLength, String label) {
        if (value != null && value.length() > maxLength) {
            throw new ApiException(HttpStatus.BAD_REQUEST, label + " không được dài quá " + maxLength + " ký tự.");
        }
    }

    public record SupplierRequest(String name, String phone, String email, String address) {}

    public record SupplierResponse(Long id, String name, String phone, String email, String address) {
        static SupplierResponse from(InventorySupplier supplier) {
            return new SupplierResponse(supplier.getId(), supplier.getName(), supplier.getPhone(),
                    supplier.getEmail(), supplier.getAddress());
        }
    }

    public record ProductOption(Long id, String name, String brand) {}

    public record SupplierProductOption(Long id, String name, String brand, List<VariantOption> variants) {}

    public record VariantOption(Long id, String sku, String sizeLabel, int stock, BigDecimal basePrice) {
        static VariantOption from(ProductVariant variant) {
            return new VariantOption(variant.getId(), variant.getSku(), variant.getSizeLabel(),
                    variant.getStock(), variant.getProduct().getBasePrice());
        }
    }

    public record AddProductRequest(Long productId) {}
}
