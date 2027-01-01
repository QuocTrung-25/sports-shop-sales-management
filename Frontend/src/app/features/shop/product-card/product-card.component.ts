import { CurrencyPipe } from '@angular/common';
import { Component, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { SportProduct } from '../../../core/models/sport-product.model';
import { FavoriteButtonComponent } from '../favorites/favorite-button.component';

export interface ProductCard {
  product: SportProduct;
  price: number | null;
  inStock: boolean;
  size?: string;
}

@Component({
  selector: 'app-product-card',
  standalone: true,
  imports: [CurrencyPipe, RouterLink, FavoriteButtonComponent],
  templateUrl: './product-card.component.html',
  host: { class: 'd-block h-100' }
})
export class ProductCardComponent {
  readonly card = input.required<ProductCard>();
  readonly failedImage = signal<string | null>(null);
}
