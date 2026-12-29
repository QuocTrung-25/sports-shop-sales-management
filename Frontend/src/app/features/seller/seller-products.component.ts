import { CurrencyPipe } from '@angular/common';
import { Component, computed, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ProductVariant, SportProduct } from '../../core/models/sport-product.model';
import { ProductService } from '../../core/services/product.service';
import { SellerPaginationComponent } from './seller-pagination.component';

interface SellerVariantRow {
  product: SportProduct;
  variant: ProductVariant;
}

@Component({
  selector: 'app-seller-products',
  standalone: true,
  imports: [CurrencyPipe, FormsModule, SellerPaginationComponent],
  templateUrl: './seller-products.component.html'
})
export class SellerProductsComponent {
  readonly products = signal<SportProduct[]>([]);
  readonly loading = signal(false);
  readonly error = signal('');
  readonly searched = signal(false);
  readonly lowStockLimit = 5;
  readonly page = signal(0);
  readonly pageSize = signal(10);
  readonly totalElements = signal(0);
  readonly totalPages = signal(0);

  name = '';
  sport = '';
  sku = '';
  size = '';

  readonly rows = computed<SellerVariantRow[]>(() => {
    return this.products().flatMap(product => (product.variants ?? []).map(variant => ({ product, variant })));
  });

  readonly lowStockCount = computed(() => this.rows().filter(row => row.variant.stock <= this.lowStockLimit).length);

  constructor(private readonly productsService: ProductService) {
    this.search();
  }

  search(): void {
    this.load(0);
  }

  load(page = this.page()): void {
    this.loading.set(true);
    this.error.set('');
    this.searched.set(true);
    this.productsService.searchSellerPage({
      name: this.name, sport: this.sport, sku: this.sku, productSize: this.size,
      page, size: this.pageSize(), sortBy: 'name', direction: 'asc'
    }).subscribe({
      next: result => {
        this.products.set(result.content);
        this.page.set(result.page);
        this.totalElements.set(result.totalElements);
        this.totalPages.set(result.totalPages);
        this.loading.set(false);
      },
      error: err => {
        this.products.set([]);
        this.totalElements.set(0);
        this.totalPages.set(0);
        this.error.set(err?.error?.message || 'Không thể tải danh sách sản phẩm.');
        this.loading.set(false);
      }
    });
  }

  changePageSize(size: number): void {
    this.pageSize.set(size);
    this.load(0);
  }

  price(row: SellerVariantRow): number {
    return row.variant.priceOverride ?? row.product.basePrice;
  }

  stockClass(stock: number): string {
    if (stock <= 0) return 'text-bg-danger';
    return stock <= this.lowStockLimit ? 'text-bg-warning' : 'text-bg-success';
  }
}
