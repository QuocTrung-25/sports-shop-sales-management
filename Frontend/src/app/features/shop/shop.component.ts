import { Component, OnInit, signal } from '@angular/core';
import { CurrencyPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { SportProduct } from '../../core/models/sport-product.model';
import { ProductService } from '../../core/services/product.service';

@Component({
  selector: 'app-shop',
  standalone: true,
  imports: [CurrencyPipe, FormsModule, RouterLink],
  templateUrl: './shop.component.html'
})
export class ShopComponent implements OnInit {
  readonly products = signal<SportProduct[]>([]);
  readonly loading = signal(true);
  readonly error = signal('');
  name = '';
  type = '';
  sport = '';
  brand = '';
  size = '';

  constructor(private readonly productService: ProductService) {}

  ngOnInit(): void { this.search(); }

  search(): void {
    this.loading.set(true);
    this.error.set('');
    this.productService.search({ name: this.name, type: this.type, sport: this.sport, brand: this.brand, size: this.size }).subscribe({
      next: products => { this.products.set(products); this.loading.set(false); },
      error: () => {
        this.error.set('Không thể tải sản phẩm. Vui lòng kiểm tra kết nối máy chủ.');
        this.loading.set(false);
      }
    });
  }

  inStock(product: SportProduct): boolean {
    return (product.variants ?? []).some(v => v.stock > 0);
  }
}
