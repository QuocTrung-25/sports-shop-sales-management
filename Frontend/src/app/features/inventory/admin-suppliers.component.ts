import { Component, OnInit, signal } from '@angular/core';
import { FormsModule, ReactiveFormsModule, FormControl, FormGroup, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { InventorySupplier, SupplierProduct, SupplierProductOption } from '../../core/models/inventory-supplier.model';
import { InventoryService } from '../../core/services/inventory.service';
import { NotificationService } from '../../core/services/notification.service';

@Component({
  selector: 'app-admin-suppliers',
  standalone: true,
  imports: [FormsModule, ReactiveFormsModule, RouterLink],
  templateUrl: './admin-suppliers.component.html'
})
export class AdminSuppliersComponent implements OnInit {
  readonly suppliers = signal<InventorySupplier[]>([]);
  readonly availableProducts = signal<SupplierProductOption[]>([]);
  readonly supplierProducts = signal<SupplierProduct[]>([]);
  readonly selectedSupplierId = signal<number | null>(null);
  readonly selectedProductId = signal<number | null>(null);
  readonly loading = signal(false);
  readonly loadingProducts = signal(false);
  readonly saving = signal(false);
  readonly error = signal('');
  readonly availableProductsError = signal('');
  readonly productsError = signal('');
  readonly success = signal('');

  readonly supplierForm = new FormGroup({
    name: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.maxLength(200)] }),
    phone: new FormControl('', { nonNullable: true, validators: Validators.maxLength(30) }),
    email: new FormControl('', { nonNullable: true, validators: Validators.maxLength(150) }),
    address: new FormControl('', { nonNullable: true, validators: Validators.maxLength(500) })
  });
  private productsRequestId = 0;

  constructor(
    private readonly inventory: InventoryService,
    private readonly notifications: NotificationService
  ) {}

  ngOnInit(): void {
    this.loadSuppliers();
    this.loadAvailableProducts();
  }

  loadSuppliers(): void {
    this.loading.set(true);
    this.error.set('');
    this.inventory.getSuppliers().subscribe({
      next: suppliers => {
        this.suppliers.set(suppliers);
        this.loading.set(false);
        if (this.selectedSupplierId() != null
            && !suppliers.some(supplier => supplier.id === this.selectedSupplierId())) {
          this.selectSupplier(null);
        }
      },
      error: error => {
        this.loading.set(false);
        this.error.set(error?.error?.message || 'Không thể tải danh sách nhà cung cấp.');
      }
    });
  }

  loadAvailableProducts(): void {
    this.availableProductsError.set('');
    this.inventory.getAvailableSupplierProducts().subscribe({
      next: products => this.availableProducts.set(products),
      error: error => this.availableProductsError.set(error?.error?.message || 'Không thể tải danh sách sản phẩm. Vui lòng kiểm tra database.')
    });
  }

  selectSupplier(value: number | string | null): void {
    const requestId = ++this.productsRequestId;
    const parsedId = value == null || value === '' ? null : Number(value);
    const supplierId = parsedId != null && Number.isSafeInteger(parsedId) && parsedId > 0 ? parsedId : null;
    this.selectedSupplierId.set(supplierId);
    this.selectedProductId.set(null);
    this.supplierProducts.set([]);
    this.productsError.set('');
    this.success.set('');
    if (supplierId == null) {
      this.loadingProducts.set(false);
      return;
    }

    this.loadingProducts.set(true);
    this.inventory.getSupplierProducts(supplierId).subscribe({
      next: products => {
        if (requestId !== this.productsRequestId) return;
        this.supplierProducts.set(products);
        this.loadingProducts.set(false);
      },
      error: error => {
        if (requestId !== this.productsRequestId) return;
        this.loadingProducts.set(false);
        this.productsError.set(error?.error?.message || 'Không thể tải sản phẩm của nhà cung cấp.');
      }
    });
  }

  setSelectedProduct(value: number | string | null): void {
    const parsedId = value == null || value === '' ? null : Number(value);
    this.selectedProductId.set(parsedId != null && Number.isSafeInteger(parsedId) && parsedId > 0 ? parsedId : null);
  }

  createSupplier(): void {
    if (this.saving()) return;
    if (this.supplierForm.invalid) {
      this.supplierForm.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    this.error.set('');
    const raw = this.supplierForm.getRawValue();
    this.inventory.createSupplier({
      name: raw.name.trim(),
      phone: raw.phone.trim() || undefined,
      email: raw.email.trim() || undefined,
      address: raw.address.trim() || undefined
    }).subscribe({
      next: supplier => {
        this.saving.set(false);
        this.supplierForm.reset();
        this.loadSuppliers();
        this.selectSupplier(supplier.id);
        this.success.set(`Đã thêm nhà cung cấp "${supplier.name}".`);
        this.notifications.show(this.success(), 'success');
      },
      error: error => {
        this.saving.set(false);
        const message = error?.error?.message || 'Không thể thêm nhà cung cấp.';
        this.error.set(message);
        this.notifications.show(message, 'danger');
      }
    });
  }

  addProduct(): void {
    const supplierId = this.selectedSupplierId();
    const productId = this.selectedProductId();
    if (supplierId == null || productId == null || this.saving()) return;
    this.saving.set(true);
    this.error.set('');
    this.inventory.addProductToSupplier(supplierId, productId).subscribe({
      next: () => {
        this.saving.set(false);
        this.selectedProductId.set(null);
        this.selectSupplier(supplierId);
        this.success.set('Đã liên kết sản phẩm với nhà cung cấp.');
        this.notifications.show(this.success(), 'success');
      },
      error: error => {
        this.saving.set(false);
        const message = error?.error?.message || 'Không thể liên kết sản phẩm với nhà cung cấp.';
        this.error.set(message);
        this.notifications.show(message, 'danger');
      }
    });
  }

  unlinkedProducts(): SupplierProductOption[] {
    const linkedIds = new Set(this.supplierProducts().map(product => product.id));
    return this.availableProducts().filter(product => !linkedIds.has(product.id));
  }
}
