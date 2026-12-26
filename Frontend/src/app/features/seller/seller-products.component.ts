import { CurrencyPipe } from '@angular/common';
import { Component, computed, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ProductVariant, SportProduct } from '../../core/models/sport-product.model';
import { ProductService } from '../../core/services/product.service';

interface SellerVariantRow {
  product: SportProduct;
  variant: ProductVariant;
}

@Component({
  selector: 'app-seller-products',
  standalone: true,
  imports: [CurrencyPipe, FormsModule],
  templateUrl: './seller-products.component.html'
})
export class SellerProductsComponent {
  readonly products = signal<SportProduct[]>([]);
  readonly loading = signal(false);
  readonly error = signal('');
  readonly searched = signal(false);
  readonly lowStockLimit = 5;

  name = '';
  sport = '';
  sku = '';
  size = '';

  readonly rows = computed<SellerVariantRow[]>(() => {
    const sku = this.sku.trim().toLowerCase();
    return this.products().flatMap(product => (product.variants ?? [])
      .filter(variant => !sku || variant.sku.toLowerCase().includes(sku))
      .map(variant => ({ product, variant })));
  });

  readonly lowStockCount = computed(() => this.rows().filter(row => row.variant.stock <= this.lowStockLimit).length);

  constructor(private readonly productsService: ProductService) {
    this.search();
  }

  search(): void {
    this.loading.set(true);
    this.error.set('');
    this.searched.set(true);
    this.productsService.search({ name: this.name, sport: this.sport, size: this.size }).subscribe({
      next: products => { this.products.set(products); this.loading.set(false); },
      error: err => {
        this.products.set([]);
        this.error.set(err?.error?.message || 'Không thể tải danh sách sản phẩm.');
        this.loading.set(false);
      }
    });
  }

  price(row: SellerVariantRow): number {
    return row.variant.priceOverride ?? row.product.basePrice;
  }

  stockClass(stock: number): string {
    if (stock <= 0) return 'text-bg-danger';
    return stock <= this.lowStockLimit ? 'text-bg-warning' : 'text-bg-success';
  }
}
