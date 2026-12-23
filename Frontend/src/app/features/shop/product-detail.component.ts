import { Component, OnInit, signal } from '@angular/core';
import { CurrencyPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { SportProduct, ProductVariant } from '../../core/models/sport-product.model';
import { ProductService } from '../../core/services/product.service';
import { InventoryService } from '../../core/services/inventory.service';

@Component({
  selector: 'app-product-detail',
  standalone: true,
  imports: [CurrencyPipe, FormsModule, RouterLink],
  templateUrl: './product-detail.component.html'
})
export class ProductDetailComponent implements OnInit {
  readonly product = signal<SportProduct | null>(null);
  readonly variants = signal<ProductVariant[]>([]);
  selected: ProductVariant | null = null;
  quantity = 1;

  constructor(
    private readonly route: ActivatedRoute,
    private readonly products: ProductService,
    private readonly inventory: InventoryService
  ) {}

  ngOnInit(): void {
    const rawId = this.route.snapshot.paramMap.get('id');
    const id = rawId ? Number(rawId) : Number.NaN;
    if (!Number.isSafeInteger(id) || id < 1) return;
    this.products.getProduct(id).subscribe(product => this.product.set(product));
    this.inventory.getProductInventory(id).subscribe(variants => {
      this.variants.set(variants);
      this.selected = variants.find(v => v.stock > 0) ?? null;
    });
  }

  selectSize(variant: ProductVariant): void {
    this.selected = variant;
    this.quantity = 1;
  }

  validQuantity(): boolean {
    return !!this.selected && this.quantity > 0 && this.quantity <= this.selected.stock;
  }
}
