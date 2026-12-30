package com.sportstore.inventory;

import java.util.List;

import com.sportstore.config.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/suppliers")
@PreAuthorize("hasRole('ADMIN')")
public class AdminSupplierRestController {

    private final InventorySupplierService suppliers;

    public AdminSupplierRestController(InventorySupplierService suppliers) {
        this.suppliers = suppliers;
    }

    @GetMapping
    public List<InventorySupplierService.SupplierResponse> listSuppliers() {
        return suppliers.listSuppliers();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public InventorySupplierService.SupplierResponse createSupplier(
            @RequestBody InventorySupplierService.SupplierRequest request) {
        return suppliers.createSupplier(request);
    }

    @GetMapping("/products")
    public List<InventorySupplierService.ProductOption> getAvailableProducts() {
        return suppliers.getAvailableProducts();
    }

    @GetMapping("/{supplierId}/products")
    public List<InventorySupplierService.SupplierProductOption> getSupplierProducts(
            @PathVariable Long supplierId) {
        return suppliers.getSupplierProducts(supplierId);
    }

    @PostMapping("/{supplierId}/products")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void addProduct(
            @PathVariable Long supplierId,
            @RequestBody InventorySupplierService.AddProductRequest request) {
        if (request == null || request.productId() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Vui lòng chọn sản phẩm.");
        }
        suppliers.addProduct(supplierId, request.productId());
    }
}
