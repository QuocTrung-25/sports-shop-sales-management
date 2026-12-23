import { Component, OnInit, computed, signal } from '@angular/core';
import { CurrencyPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';

import { ProductVariant, SportProduct } from '../../core/models/sport-product.model';
import { AuthService } from '../../core/services/auth.service';
import { InventoryService } from '../../core/services/inventory.service';
import { ProductService } from '../../core/services/product.service';

@Component({
  selector: 'app-inventory',
  standalone: true,
  imports: [CurrencyPipe, FormsModule],
  templateUrl: './inventory.component.html'
})
export class InventoryComponent implements OnInit {
  private readonly pageSize = 12;

  readonly variants = signal<ProductVariant[]>([]);
  readonly products = signal<SportProduct[]>([]);
  readonly searchTerm = signal('');
  readonly error = signal('');
  readonly successMessage = signal('');
  readonly currentPage = signal(0);
  readonly stockDrafts = new Map<number, number>();

  readonly filteredVariants = computed(() => {
    const q = this.searchTerm().trim().toLowerCase();
    if (!q) return this.variants();
    return this.variants().filter(v =>
      (v.sku && v.sku.toLowerCase().includes(q)) ||
      (v.productName && v.productName.toLowerCase().includes(q)) ||
      (v.sizeLabel && v.sizeLabel.toLowerCase().includes(q))
    );
  });
  readonly pageCount = computed(() => Math.ceil(this.filteredVariants().length / this.pageSize));
  readonly visibleVariants = computed(() => {
    const start = this.currentPage() * this.pageSize;
    return this.filteredVariants().slice(start, start + this.pageSize);
  });

  constructor(
    private readonly inventory: InventoryService,
    private readonly productService: ProductService,
    private readonly auth: AuthService
  ) {}

  get isAdmin(): boolean {
    return this.auth.getRole() === 'ROLE_ADMIN';
  }

  ngOnInit(): void {
    this.loadInventory();
    this.loadProducts();
  }

  loadInventory(): void {
    this.inventory.getInventory().subscribe({
      next: (items) => {
        this.variants.set(items);
        this.currentPage.set(0);
        for (const item of items) {
          if (item.id != null) {
            this.stockDrafts.set(item.id, item.stock);
          }
        }
      },
      error: () => this.error.set('Không thể tải danh sách tồn kho.')
    });
  }

  loadProducts(): void {
    this.productService.getProducts().subscribe({
      next: (products) => this.products.set(products),
      error: (err) => this.error.set(err?.error?.message || 'Không thể tải giá sản phẩm.')
    });
  }

  setSearchTerm(value: string): void {
    this.searchTerm.set(value);
    this.currentPage.set(0);
  }

  getPrice(variant: ProductVariant): number | null {
    if (variant.priceOverride != null) return variant.priceOverride;
    if (variant.productBasePrice != null) return variant.productBasePrice;
    return this.products().find(product => product.id === variant.productId)?.basePrice ?? null;
  }

  goToPage(page: number): void {
    if (page >= 0 && page < this.pageCount()) {
      this.currentPage.set(page);
    }
  }

  getDraftStock(variant: ProductVariant): number {
    if (variant.id == null) return variant.stock;
    return this.stockDrafts.get(variant.id) ?? variant.stock;
  }

  setDraftStock(variantId: number | undefined, value: number): void {
    if (variantId != null) {
      this.stockDrafts.set(variantId, Number(value));
    }
  }

  saveAbsoluteStock(variant: ProductVariant): void {
    if (variant.id == null) return;
    const newStock = this.getDraftStock(variant);
    this.error.set('');
    this.successMessage.set('');
    this.inventory.updateStock(variant.id, newStock).subscribe({
      next: (updated) => {
        this.successMessage.set(`Đã cập nhật tồn kho SKU ${updated.sku} thành ${updated.stock}.`);
        this.loadInventory();
      },
      error: (err) => {
        this.error.set(err?.error?.message || 'Không thể cập nhật tồn kho.');
      }
    });
  }

}
