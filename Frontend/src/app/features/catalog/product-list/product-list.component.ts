import { Component, OnInit, computed, signal } from '@angular/core';
import { CurrencyPipe, NgFor } from '@angular/common';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';

import { ProductVariant, SportProduct } from '../../../core/models/sport-product.model';
import { ProductService } from '../../../core/services/product.service';
import { ProductFormComponent } from '../product-form/product-form.component';

@Component({
  selector: 'app-product-list',
  standalone: true,
  imports: [CurrencyPipe, NgFor, ReactiveFormsModule, ProductFormComponent],
  templateUrl: './product-list.component.html'
})
export class ProductListComponent implements OnInit {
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

  constructor(private readonly productService: ProductService) {}

  ngOnInit(): void {
    this.loadProducts();
  }

  loadProducts(): void {
    this.loading.set(true);
    this.error.set('');
    const filters = this.filterForm.getRawValue();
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

  resetFilters(): void {
    this.filterForm.reset({ name: '', type: '', sport: '', brand: '', size: '' });
    this.loadProducts();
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
    this.formError.set('');
    this.successMessage.set('');
    if (product.id != null) {
      this.productService.updateProduct(product.id, product).subscribe({
        next: () => {
          this.successMessage.set('Đã cập nhật sản phẩm thành công.');
          this.cancelForm();
          this.loadProducts();
        },
        error: (err) => {
          this.formError.set(err?.error?.message || 'Không thể cập nhật sản phẩm.');
        }
      });
    } else {
      this.productService.createProduct(product).subscribe({
        next: () => {
          this.successMessage.set('Đã thêm sản phẩm mới thành công.');
          this.cancelForm();
          this.loadProducts();
        },
        error: (err) => {
          this.formError.set(err?.error?.message || 'Không thể thêm sản phẩm.');
        }
      });
    }
  }

  deactivateProduct(product: SportProduct): void {
    if (!product.id) return;
    if (!confirm(`Xác nhận ngừng kinh doanh sản phẩm "${product.name}"?`)) {
      return;
    }
    this.error.set('');
    this.successMessage.set('');
    this.productService.deleteProduct(product.id).subscribe({
      next: () => {
        this.successMessage.set(`Đã ngừng kinh doanh "${product.name}".`);
        this.loadProducts();
      },
      error: (err) => {
        this.error.set(err?.error?.message || 'Không thể ngừng kinh doanh sản phẩm.');
      }
    });
  }
}
