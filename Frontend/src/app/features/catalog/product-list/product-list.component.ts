import { Component, OnInit, signal } from '@angular/core';
import { CurrencyPipe } from '@angular/common';

import { SportProduct } from '../../../core/models/sport-product.model';
import { ProductService } from '../../../core/services/product.service';
import { ProductFormComponent } from '../product-form/product-form.component';
import { NavbarComponent } from '../../../shared/components/navbar/navbar.component';

@Component({
  selector: 'app-product-list',
  standalone: true,
  imports: [CurrencyPipe, ProductFormComponent, NavbarComponent],
  templateUrl: './product-list.component.html'
})
export class ProductListComponent implements OnInit {

  readonly products = signal<SportProduct[]>([]);
  readonly loading = signal(true);
  readonly error = signal('');

  constructor(private readonly productService: ProductService) {}

  ngOnInit(): void {
    this.productService.getProducts().subscribe({
      next: (products) => {
        this.products.set(products);
        this.loading.set(false);
      },
      error: () => {
        this.error.set('Không thể tải danh sách sản phẩm.');
        this.loading.set(false);
      }
    });
  }

  createProduct(product: SportProduct): void {
    this.productService.createProduct(product).subscribe({
      next: (created) => this.products.update((items) => [...items, created]),
      error: () => this.error.set('Không thể thêm sản phẩm.')
    });
  }
}
