import { CurrencyPipe } from '@angular/common';
import { Component, computed, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ProductVariant, SportProduct, variantPrice, variantPosPrice } from '../../core/models/sport-product.model';
import { ProductService } from '../../core/services/product.service';
import { NotificationService } from '../../core/services/notification.service';
import { ProductFormComponent } from '../catalog/product-form/product-form.component';

interface SellerProductRow {
  product: SportProduct;
  variants: ProductVariant[];
}

@Component({
  selector: 'app-seller-products',
  standalone: true,
  imports: [CurrencyPipe, FormsModule, ProductFormComponent],
  templateUrl: './seller-products.component.html'
})
export class SellerProductsComponent {
  readonly products = signal<SportProduct[]>([]);
  readonly loading = signal(false);
  readonly error = signal('');
  readonly loadError = signal('');
  readonly showForm = signal(false);
  readonly editingProduct = signal<SportProduct | null>(null);
  readonly saving = signal(false);
  readonly formError = signal('');
  readonly activeFilters = signal({ name: '', sport: '', sku: '', size: '' });
  readonly hasActiveFilters = computed(() => Object.values(this.activeFilters())
    .some(value => value.trim().length > 0));
  readonly lowStockLimit = 5;

  name = '';
  sport = '';
  sku = '';
  size = '';

  readonly rows = computed<SellerProductRow[]>(() => {
    const filters = this.activeFilters();
    const sku = filters.sku.trim().toLowerCase();
    const name = filters.name.trim().toLowerCase();
    const sport = filters.sport.trim().toLowerCase();
    const size = filters.size.trim().toLowerCase();
    return this.products().flatMap(product => {
      if (name && !product.name.toLowerCase().includes(name)) return [];
      if (sport && !product.sport.toLowerCase().includes(sport)) return [];
      const variants = (product.variants ?? [])
        .filter(variant => (!sku || variant.sku.toLowerCase().includes(sku))
          && (!size || variant.sizeLabel.toLowerCase().includes(size)))
        .sort((left, right) => left.sizeLabel.localeCompare(right.sizeLabel, undefined, { numeric: true }));
      return variants.length ? [{ product, variants }] : [];
    });
  });

  readonly lowStockCount = computed(() =>
    this.rows().reduce((count, row) =>
      count + row.variants.filter(variant => variant.stock <= this.lowStockLimit).length, 0));

  constructor(
    private readonly productsService: ProductService,
    private readonly notifications: NotificationService
  ) {
    this.loadProducts();
  }

  search(): void {
    this.activeFilters.set({ name: this.name, sport: this.sport, sku: this.sku, size: this.size });
  }

  sizeSummary(row: SellerProductRow): string {
    const labels = row.variants.map(variant => variant.sizeLabel.trim().split(/\s+/));
    const sharedPrefix = labels.length > 1 && labels.every(parts => parts[0].toLowerCase() === labels[0][0].toLowerCase())
      ? labels[0][0]
      : null;
    return sharedPrefix
      ? `${sharedPrefix} ${labels.map(parts => parts.slice(1).join(' ')).filter(Boolean).join(' ')}`
      : labels.map(parts => parts.join(' ')).join(' ');
  }

  loadProducts(): void {
    this.loading.set(true);
    this.loadError.set('');
    this.productsService.getSellerProducts().subscribe({
      next: products => { this.products.set(products); this.loading.set(false); },
      error: err => {
        this.products.set([]);
        this.loadError.set(err?.error?.detail || err?.error?.message || 'Không thể tải danh sách sản phẩm. Vui lòng thử lại.');
        this.loading.set(false);
      }
    });
  }

  openCreate(): void {
    this.editingProduct.set(null);
    this.formError.set('');
    this.showForm.set(true);
  }

  openEdit(product: SportProduct): void {
    this.editingProduct.set(product);
    this.formError.set('');
    this.showForm.set(true);
  }

  cancelForm(): void {
    this.editingProduct.set(null);
    this.formError.set('');
    this.showForm.set(false);
  }

  saveProduct(product: SportProduct): void {
    if (this.saving()) return;
    this.saving.set(true);
    this.formError.set('');
    const request = product.id == null
      ? this.productsService.createSellerProduct(product)
      : this.productsService.updateSellerProduct(product.id, product);
    request.subscribe({
      next: () => {
        this.saving.set(false);
        this.notifications.show(product.id == null ? 'Đã thêm sản phẩm.' : 'Đã cập nhật sản phẩm.', 'success');
        this.cancelForm();
        this.loadProducts();
      },
      error: error => {
        const message = error?.error?.message || 'Không thể lưu sản phẩm.';
        this.saving.set(false);
        this.formError.set(message);
        this.notifications.show(message, 'danger');
      }
    });
  }

  deactivateProduct(product: SportProduct): void {
    if (product.id == null || !window.confirm(`Ngừng kinh doanh "${product.name}"?`)) return;
    this.productsService.deactivateSellerProduct(product.id).subscribe({
      next: () => {
        this.notifications.show(`Đã ngừng kinh doanh "${product.name}".`, 'success');
        this.loadProducts();
      },
      error: error => {
        const message = error?.error?.message || 'Không thể ngừng kinh doanh sản phẩm.';
        this.error.set(message);
        this.notifications.show(message, 'danger');
      }
    });
  }

  price(product: SportProduct, variant: ProductVariant): number {
    return variantPosPrice(product, variant) ?? 0;
  }

  onlinePrice(product: SportProduct, variant: ProductVariant): number {
    return variantPrice(product, variant) ?? 0;
  }

  profit(product: SportProduct, variant: ProductVariant): number {
    return this.price(product, variant) - product.basePrice;
  }

  stockClass(stock: number): string {
    if (stock <= 0) return 'text-bg-danger';
    return stock <= this.lowStockLimit ? 'text-bg-warning' : 'text-bg-success';
  }
}
