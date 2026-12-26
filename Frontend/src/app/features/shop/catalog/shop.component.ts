import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { CurrencyPipe, NgTemplateOutlet } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { PRODUCT_TYPES, SportProduct, variantPrice } from '../../../core/models/sport-product.model';
import { ProductService } from '../../../core/services/product.service';
import { NavbarComponent } from '../../../shared/components/navbar/navbar.component';

const VND_PER_PRICE_UNIT = 1000;
const SIZES_BY_TYPE: Partial<Record<string, readonly string[]>> = {
  CLOTHING: ['S', 'L', 'XL', 'XXL'],
  SHOES: ['38', '39', '40', '41', '42', '43', '44']
};

interface VariantFilters {
  size: string;
  minPrice: number | null;
  maxPrice: number | null;
}

@Component({
  selector: 'app-shop',
  standalone: true,
  imports: [CurrencyPipe, FormsModule, NgTemplateOutlet, RouterLink, NavbarComponent],
  templateUrl: './shop.component.html'
})
export class ShopComponent implements OnInit {
  private readonly products = signal<SportProduct[]>([]);
  private readonly appliedFilters = signal<VariantFilters>({ size: '', minPrice: null, maxPrice: null });
  readonly catalogOnly = inject(ActivatedRoute).snapshot.data['catalogOnly'] === true;
  readonly types = PRODUCT_TYPES;
  readonly brands = signal<string[]>([]);
  readonly brandsError = signal('');
  readonly sports = signal<string[]>([]);
  readonly sportsError = signal('');
  readonly loading = signal(false);
  readonly error = signal('');
  readonly priceError = signal('');
  readonly cards = computed(() => {
    const { size, minPrice, maxPrice } = this.appliedFilters();
    const filterByPrice = minPrice !== null || maxPrice !== null;
    const matchesPrice = (price: number | null) => !filterByPrice
      || (price !== null && (minPrice === null || price >= minPrice) && (maxPrice === null || price <= maxPrice));

    return this.products().flatMap(product => {
      const basePrice = product.basePrice ?? product.price ?? null;
      const variants = product.variants ?? [];
      const matchingVariants = variants.filter(variant =>
        (!size || variant.sizeLabel.toLowerCase() === size.toLowerCase())
        && matchesPrice(variantPrice(product, variant))
      );
      const matches = variants.length ? matchingVariants.length > 0 : !size && matchesPrice(basePrice);
      if (!matches) return [];

      const available = matchingVariants.find(variant => variant.stock > 0);
      const selected = size || filterByPrice ? available ?? matchingVariants[0] : undefined;
      return [{
        product,
        inStock: !!available,
        price: selected ? variantPrice(product, selected) : basePrice,
        size: selected?.sizeLabel ?? size
      }];
    });
  });
  name = '';
  type = '';
  sport = '';
  brand = '';
  selectedBrands: string[] = [];
  size = '';
  minPriceInThousands: number | null = null;
  maxPriceInThousands: number | null = null;

  get sizeOptions(): readonly string[] {
    return SIZES_BY_TYPE[this.type] ?? [];
  }

  constructor(private readonly productService: ProductService) {}

  ngOnInit(): void {
    this.productService.getBrands().subscribe({
      next: brands => this.brands.set(brands),
      error: () => this.brandsError.set('Không thể tải danh sách thương hiệu. Tải lại trang để thử lại.')
    });
    this.productService.getSports().subscribe({
      next: sports => this.sports.set(sports),
      error: () => this.sportsError.set('Không thể tải danh sách môn thể thao. Tải lại trang để thử lại.')
    });
    this.search();
  }

  search(): void {
    if (this.loading()) return;
    const minPrice = this.minPriceInThousands === null ? null : this.minPriceInThousands * VND_PER_PRICE_UNIT;
    const maxPrice = this.maxPriceInThousands === null ? null : this.maxPriceInThousands * VND_PER_PRICE_UNIT;
    if ((minPrice !== null && (!Number.isFinite(minPrice) || minPrice < 0))
        || (maxPrice !== null && (!Number.isFinite(maxPrice) || maxPrice < 0))
        || (minPrice !== null && maxPrice !== null && minPrice > maxPrice)) {
      this.priceError.set('Nhập giá từ 0 trở lên và giá tối thiểu không lớn hơn giá tối đa.');
      return;
    }
    this.priceError.set('');
    this.error.set('');
    this.loading.set(true);
    const variantFilters = { size: this.size.trim(), minPrice, maxPrice };
    const filters = {
      name: this.name, type: this.type, sport: this.sport,
      brand: this.catalogOnly ? this.selectedBrands : this.brand,
      ...variantFilters
    };
    this.productService.search(filters).pipe(finalize(() => this.loading.set(false))).subscribe({
      next: products => {
        this.appliedFilters.set(variantFilters);
        this.products.set(products);
      },
      error: () => this.error.set('Không thể tải sản phẩm. Vui lòng thử lại.')
    });
  }

  setType(type: string): void {
    this.type = type;
    this.size = '';
  }

  setBrand(brand: string, checked: boolean): void {
    this.selectedBrands = checked
      ? [...this.selectedBrands, brand]
      : this.selectedBrands.filter(selected => selected !== brand);
  }

  clearFilters(): void {
    this.setType('');
    this.sport = '';
    this.selectedBrands = [];
    this.minPriceInThousands = null;
    this.maxPriceInThousands = null;
    this.search();
  }
}
