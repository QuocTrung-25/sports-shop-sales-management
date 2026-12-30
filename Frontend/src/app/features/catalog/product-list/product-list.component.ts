import { Component, ElementRef, OnInit, ViewChild, computed, signal } from '@angular/core';
import { CurrencyPipe, NgFor } from '@angular/common';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';

import { ProductVariant, SportProduct, productOnlinePrice, variantPrice } from '../../../core/models/sport-product.model';
import { ProductService } from '../../../core/services/product.service';
import { NotificationService } from '../../../core/services/notification.service';
import { ProductFormComponent } from '../product-form/product-form.component';

@Component({
  selector: 'app-product-list',
  standalone: true,
  imports: [CurrencyPipe, NgFor, ReactiveFormsModule, RouterLink, ProductFormComponent],
  templateUrl: './product-list.component.html',
  styles: [`
    .product-editor-anchor { scroll-margin-top: 1rem; }
    .catalog-admin-product-table { min-width: 1400px; table-layout: fixed; }
    .catalog-admin-product-table.catalog-best-selling-table { min-width: 1480px; }
    .catalog-admin-product-table thead th {
      white-space: normal;
      overflow-wrap: anywhere;
      line-height: 1.2;
      vertical-align: middle;
    }
    .catalog-admin-product-table th:nth-child(1) { width: 3rem; }
    .catalog-admin-product-table th:nth-child(2) { width: 12rem; }
    .catalog-admin-product-table th:nth-child(3) { width: 6rem; }
    .catalog-admin-product-table th:nth-child(4) { width: 7rem; }
    .catalog-admin-product-table th:nth-child(5) { width: 8rem; }
    .catalog-admin-product-table th:nth-child(6) { width: 8rem; }
    .catalog-admin-product-table th:nth-child(7) { width: 6rem; }
    .catalog-admin-product-table th:nth-child(8) { width: 11rem; }
    .catalog-admin-product-table th:nth-child(9),
    .catalog-admin-product-table th:nth-child(10) { width: 8rem; }
    .catalog-admin-product-table th:nth-child(11) { width: 5rem; }
    .catalog-admin-product-table th:last-child { width: 8rem; }
    .catalog-admin-product-table .catalog-product-name,
    .catalog-admin-product-table .catalog-cell-truncate { display: block; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
    .catalog-admin-product-table .catalog-variants-list { max-height: 2.5rem; overflow: hidden; }
    .catalog-admin-product-table .catalog-variant-badge { max-width: 100%; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
  `]
})
export class ProductListComponent implements OnInit {
  @ViewChild('productEditor') private productEditor?: ElementRef<HTMLElement>;
  private readonly pageSize = 12;

  readonly products = signal<SportProduct[]>([]);
  readonly currentPage = signal(0);
  readonly pageCount = computed(() => Math.ceil(this.products().length / this.pageSize));
  readonly pageNumbers = computed(() => Array.from({ length: this.pageCount() }, (_, index) => index));
  readonly visibleProducts = computed(() => {
    const start = this.currentPage() * this.pageSize;
    return this.products().slice(start, start + this.pageSize);
  });
  readonly loading = signal(true);
  readonly sort = signal('');
  readonly period = signal('MONTH');
  readonly fromDate = signal('');
  readonly toDate = signal('');
  readonly bestSelling = computed(() => this.sort() === 'best_selling');
  readonly saving = signal(false);
  readonly changingStatusId = signal<number | null>(null);
  readonly error = signal('');
  readonly formError = signal('');
  readonly successMessage = signal('');
  readonly editingProduct = signal<SportProduct | null>(null);
  readonly showForm = signal(false);

  readonly filterForm = new FormGroup({
    name: new FormControl('', { nonNullable: true }),
    type: new FormControl('', { nonNullable: true }),
    sport: new FormControl('', { nonNullable: true }),
    brand: new FormControl('', { nonNullable: true }),
    size: new FormControl('', { nonNullable: true })
  });

  constructor(
    private readonly productService: ProductService,
    private readonly notifications: NotificationService,
    private readonly route: ActivatedRoute
  ) {}

  ngOnInit(): void {
    this.route.queryParamMap.subscribe(params => {
      this.sort.set(params.get('sort') ?? '');
      this.period.set(params.get('period') ?? 'MONTH');
      this.fromDate.set(params.get('from') ?? '');
      this.toDate.set(params.get('to') ?? '');
      this.loadProducts();
    });
  }

  loadProducts(): void {
    this.loading.set(true);
    this.error.set('');
    const filters: Record<string, string> = { ...this.filterForm.getRawValue() };
    filters['includeInactive'] = 'true';
    if (this.bestSelling()) {
      filters['sort'] = 'best_selling';
      filters['period'] = this.period();
      if (this.period() === 'CUSTOM') {
        filters['from'] = this.fromDate();
        filters['to'] = this.toDate();
      }
    }
    this.productService.search(filters).subscribe({
      next: (products) => {
        this.products.set(products);
        this.currentPage.set(0);
        this.loading.set(false);
      },
      error: (err) => {
        this.error.set(err?.error?.message || 'Không thể tải danh sách sản phẩm.');
        this.loading.set(false);
      }
    });
  }

  goToPage(page: number): void {
    if (page >= 0 && page < this.pageCount()) {
      this.currentPage.set(page);
    }
  }

  trackProduct(_index: number, product: SportProduct): SportProduct {
    return product;
  }

  trackVariant(_index: number, variant: ProductVariant): ProductVariant {
    return variant;
  }

  minOnlinePrice(product: SportProduct): number | null {
    return productOnlinePrice(product);
  }

  maxOnlinePrice(product: SportProduct): number | null {
    const prices = (product.variants ?? [])
      .map(variant => variantPrice(product, variant))
      .filter((price): price is number => price != null);
    return prices.length ? Math.max(...prices) : productOnlinePrice(product);
  }

  resetFilters(): void {
    this.filterForm.reset({ name: '', type: '', sport: '', brand: '', size: '' });
    this.loadProducts();
  }

  openCreate(): void {
    this.editingProduct.set(null);
    this.formError.set('');
    this.showForm.set(true);
    this.scrollToProductEditor();
  }

  openEdit(product: SportProduct): void {
    this.editingProduct.set(product);
    this.formError.set('');
    this.showForm.set(true);
    this.scrollToProductEditor();
  }

  cancelForm(): void {
    this.editingProduct.set(null);
    this.formError.set('');
    this.showForm.set(false);
  }

  private scrollToProductEditor(): void {
    setTimeout(() => {
      this.productEditor?.nativeElement.scrollIntoView({ behavior: 'smooth', block: 'start' });
    });
  }

  saveProduct(product: SportProduct): void {
    if (this.saving()) return;
    this.formError.set('');
    this.successMessage.set('');
    this.saving.set(true);
    if (product.id != null) {
      this.productService.updateProduct(product.id, product).subscribe({
        next: () => {
          this.saving.set(false);
          this.successMessage.set('Đã cập nhật sản phẩm thành công.');
          this.notifications.show('Đã cập nhật sản phẩm thành công.', 'success');
          this.cancelForm();
          this.loadProducts();
        },
        error: (err) => {
          this.saving.set(false);
          const message = err?.error?.message || 'Không thể cập nhật sản phẩm.';
          this.formError.set(message);
          this.notifications.show(message, 'danger');
        }
      });
    } else {
      this.productService.createProduct(product).subscribe({
        next: () => {
          this.saving.set(false);
          this.successMessage.set('Đã thêm sản phẩm mới thành công.');
          this.notifications.show('Đã thêm sản phẩm mới thành công.', 'success');
          this.cancelForm();
          this.loadProducts();
        },
        error: (err) => {
          this.saving.set(false);
          const message = err?.error?.message || 'Không thể thêm sản phẩm.';
          this.formError.set(message);
          this.notifications.show(message, 'danger');
        }
      });
    }
  }

  deactivateProduct(product: SportProduct): void {
    if (this.changingStatusId() !== null) return;
    if (!product.id) return;
    if (!confirm(`Xác nhận ngừng kinh doanh sản phẩm "${product.name}"?`)) {
      return;
    }
    this.error.set('');
    this.successMessage.set('');
    this.changingStatusId.set(product.id);
    this.productService.deleteProduct(product.id).subscribe({
      next: () => {
        this.changingStatusId.set(null);
        this.successMessage.set(`Đã ngừng kinh doanh "${product.name}".`);
        this.notifications.show(`Đã ngừng kinh doanh "${product.name}".`, 'success');
        this.loadProducts();
      },
      error: (err) => {
        this.changingStatusId.set(null);
        const message = err?.error?.message || 'Không thể ngừng kinh doanh sản phẩm.';
        this.error.set(message);
        this.notifications.show(message, 'danger');
      }
    });
  }
}
