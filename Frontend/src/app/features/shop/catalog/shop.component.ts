import { Component, ElementRef, OnInit, ViewChild, computed, inject, signal } from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { finalize } from 'rxjs';
import { PRODUCT_TYPES, SportProduct, productOnlinePrice, variantPrice } from '../../../core/models/sport-product.model';
import { ProductService } from '../../../core/services/product.service';
import { ListPaginationComponent } from '../../../shared/components/list-pagination/list-pagination.component';
import { paginateList } from '../../../shared/components/list-pagination/list-pagination';
import { ProductCardComponent } from '../product-card/product-card.component';

const VND_PER_PRICE_UNIT = 1000;
const CATALOG_PAGE_SIZE = 9;

interface VariantFilters {
  size: string;
  minPrice: number | null;
  maxPrice: number | null;
}

@Component({
  selector: 'app-shop',
  standalone: true,
  imports: [FormsModule, NgTemplateOutlet, ProductCardComponent, ListPaginationComponent],
  templateUrl: './shop.component.html'
})
export class ShopComponent implements OnInit {
  @ViewChild('catalogResults') private catalogResults?: ElementRef<HTMLElement>;
  private readonly products = signal<SportProduct[]>([]);
  private readonly appliedFilters = signal<VariantFilters>({ size: '', minPrice: null, maxPrice: null });
  private readonly initialFilters = inject(ActivatedRoute).snapshot.queryParamMap;
  readonly types = PRODUCT_TYPES;
  readonly brands = signal<string[]>([]);
  readonly brandsError = signal('');
  readonly sports = signal<string[]>([]);
  readonly sportsError = signal('');
  readonly sizeOptions = signal<string[]>([]);
  readonly sizeOptionsError = signal('');
  readonly loading = signal(false);
  readonly error = signal('');
  readonly priceError = signal('');
  readonly cards = computed(() => {
    const { size, minPrice, maxPrice } = this.appliedFilters();
    const filterByPrice = minPrice !== null || maxPrice !== null;
    const matchesPrice = (price: number | null) => !filterByPrice
      || (price !== null && (minPrice === null || price >= minPrice) && (maxPrice === null || price <= maxPrice));

    return this.products().flatMap(product => {
      const basePrice = productOnlinePrice(product);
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
  readonly pagination = paginateList(this.cards, CATALOG_PAGE_SIZE);
  name = '';
  type = '';
  sport = '';
  selectedBrands: string[] = [];
  size = '';
  minPriceInThousands: number | null = null;
  maxPriceInThousands: number | null = null;

  loadSizeOptions(): void {
    this.sizeOptions.set([]);
    this.sizeOptionsError.set('');
    if (!this.type) return;
    this.productService.search({ type: this.type }).subscribe({
      next: products => {
        const sizes = new Set(products.flatMap(product =>
          (product.variants ?? []).map(variant => variant.sizeLabel.trim()).filter(Boolean)));
        this.sizeOptions.set(Array.from(sizes).sort((left, right) =>
          left.localeCompare(right, undefined, { numeric: true })));
      },
      error: () => this.sizeOptionsError.set('Không thể tải kích cỡ từ dữ liệu sản phẩm.')
    });
  }

  constructor(private readonly productService: ProductService) {}

  ngOnInit(): void {
    const requestedType = this.initialFilters.get('type');
    this.type = this.types.find(type => type.value === requestedType)?.value ?? '';
    this.sport = this.initialFilters.get('sport') ?? '';
    this.selectedBrands = this.initialFilters.getAll('brand');
    this.productService.getBrands().subscribe({
      next: brands => this.brands.set(brands),
      error: () => this.brandsError.set('Không thể tải danh sách thương hiệu. Tải lại trang để thử lại.')
    });
    this.productService.getSports().subscribe({
      next: sports => this.sports.set(sports.map(sport => sport.name)),
      error: () => this.sportsError.set('Không thể tải danh sách môn thể thao. Tải lại trang để thử lại.')
    });
    this.loadSizeOptions();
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
      brand: this.selectedBrands,
      ...variantFilters
    };
    this.productService.search(filters).pipe(finalize(() => this.loading.set(false))).subscribe({
      next: products => {
        this.pagination.reset();
        this.appliedFilters.set(variantFilters);
        this.products.set(products);
      },
      error: () => this.error.set('Không thể tải sản phẩm. Vui lòng thử lại.')
    });
  }

  goToPage(page: number): void {
    if (this.pagination.goToPage(page)) this.catalogResults?.nativeElement.scrollIntoView({ block: 'start' });
  }

  setType(type: string): void {
    this.type = type;
    this.size = '';
    this.loadSizeOptions();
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

  hasActiveFilters(): boolean {
    return !!(this.name.trim() || this.type || this.sport.trim() || this.selectedBrands.length
      || this.size.trim() || this.minPriceInThousands !== null || this.maxPriceInThousands !== null);
  }
}
