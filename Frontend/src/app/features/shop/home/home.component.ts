import { Component, DestroyRef, OnInit, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { catchError, finalize, forkJoin, map, of } from 'rxjs';
import { SportProduct } from '../../../core/models/sport-product.model';
import { ProductService } from '../../../core/services/product.service';
import { NavbarComponent } from '../../../shared/components/navbar/navbar.component';
import { ProductCard, ProductCardComponent } from '../product-card/product-card.component';

const HOME_PRODUCT_COUNT = 4;
const BRAND_COVER_TYPES = new Set(['SHOES', 'EQUIPMENT']);

function toProductCard(product: SportProduct): ProductCard {
  return {
    product,
    price: product.basePrice ?? product.price ?? null,
    inStock: product.variants?.some(variant => variant.stock > 0) ?? false
  };
}

@Component({
  selector: 'app-home',
  standalone: true,
  imports: [NavbarComponent, ProductCardComponent, RouterLink],
  templateUrl: './home.component.html',
  styleUrl: './home.component.scss'
})
export class HomeComponent implements OnInit {
  private readonly productService = inject(ProductService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly products = signal<SportProduct[]>([]);
  private readonly bestSellers = signal<SportProduct[]>([]);
  private readonly failedBrandImages = signal(new Set<string>());
  private readonly brandNames = toSignal(this.productService.getBrands().pipe(catchError(() => of([]))), {
    initialValue: []
  });
  readonly loading = signal(true);
  readonly error = signal(false);
  readonly newArrivalCards = toSignal(this.productService.getNewArrivals().pipe(
    map(products => products.map(toProductCard)),
    catchError(() => of(null))
  ));
  readonly featuredBrands = computed(() => {
    const covers = new Map<string, SportProduct>();
    const failedImages = this.failedBrandImages();
    for (const product of this.products()) {
      if (!product.imageUrl || failedImages.has(product.imageUrl)) continue;
      const brand = product.brand.trim().toUpperCase();
      const current = covers.get(brand);
      if (!current || (!BRAND_COVER_TYPES.has(current.type) && BRAND_COVER_TYPES.has(product.type))) {
        covers.set(brand, product);
      }
    }
    return this.brandNames().map(name => ({ name, imageUrl: covers.get(name.trim().toUpperCase())?.imageUrl }));
  });

  readonly featuredTitle = computed(() => this.bestSellers().length ? 'Sản phẩm bán chạy' : 'Sản phẩm nổi bật');
  readonly featuredCards = computed<(ProductCard & { suggested: boolean })[]>(() => {
    const bestSellers = this.bestSellers();
    const rankedIds = new Set(bestSellers.map(product => product.id));
    const suggestions = this.products()
      .filter(product => !rankedIds.has(product.id))
      .map(toProductCard)
      .sort((a, b) => Number(b.inStock) - Number(a.inStock));

    return [...bestSellers.map(toProductCard), ...suggestions].slice(0, HOME_PRODUCT_COUNT).map(card => ({
      ...card,
      suggested: bestSellers.length > 0 && !rankedIds.has(card.product.id)
    }));
  });

  readonly sports = [
    {
      name: 'Bóng đá',
      image: 'assets/store/home-football.webp',
      description: 'Giày sân cỏ nhân tạo, áo đấu và phụ kiện ra sân.',
      categories: [{ label: 'Giày đá bóng', type: 'SHOES' }, { label: 'Trang phục', type: 'CLOTHING' }]
    },
    {
      name: 'Pickleball',
      image: 'assets/store/home-pickleball.webp',
      description: 'Vợt và trang phục cho buổi tập và thi đấu.',
      categories: [{ label: 'Vợt pickleball', type: 'EQUIPMENT' }, { label: 'Trang phục', type: 'CLOTHING' }]
    }
  ];

  ngOnInit(): void {
    forkJoin({
      products: this.productService.getProducts(),
      bestSellers: this.productService.getBestSellers().pipe(catchError(() => of([])))
    }).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.loading.set(false))
    ).subscribe({
      next: ({ products, bestSellers }) => {
        this.products.set(products);
        this.bestSellers.set(bestSellers);
      },
      error: () => this.error.set(true)
    });
  }

  markBrandImageUnavailable(url: string): void {
    this.failedBrandImages.update(failed => new Set([...failed, url]));
  }
}
