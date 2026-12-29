import { Component, DestroyRef, ElementRef, OnInit, ViewChild, computed, signal } from '@angular/core';
import { CurrencyPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { catchError, of, switchMap } from 'rxjs';
import { SportProduct, ProductVariant, variantPrice } from '../../../core/models/sport-product.model';
import { ProductService } from '../../../core/services/product.service';
import { CartService } from '../../../core/services/cart.service';
import { AuthService } from '../../../core/services/auth.service';
import { NavbarComponent } from '../../../shared/components/navbar/navbar.component';
import { ProductReviewsComponent } from './product-reviews/product-reviews.component';
import { SizeGuideComponent } from './size-guide/size-guide.component';
import { PRODUCT_SIZE_GUIDES } from '../../../core/models/product-size-guide.model';
import { FavoriteButtonComponent } from '../favorites/favorite-button.component';

@Component({
  selector: 'app-product-detail',
  standalone: true,
  imports: [ProductReviewsComponent, SizeGuideComponent, CurrencyPipe, FormsModule, RouterLink, NavbarComponent, FavoriteButtonComponent],
  templateUrl: './product-detail.component.html',
  styleUrl: '../../../shared/styles/success-dialog.scss',
  styles: [`.product-description { white-space: pre-wrap; overflow-wrap: anywhere; }`]
})
export class ProductDetailComponent implements OnInit {
  @ViewChild('cartSuccessDialog') private cartSuccessDialog?: ElementRef<HTMLDialogElement>;
  readonly product = signal<SportProduct | null>(null);
  readonly variants = computed(() => this.product()?.variants ?? []);
  readonly sizeGuide = computed(() => PRODUCT_SIZE_GUIDES.get(this.product()?.type ?? ''));
  readonly showSizePicker = computed(() => !!this.sizeGuide() ||
    this.variants().some(variant => variant.sizeLabel.trim().toLowerCase() !== 'mặc định'));
  readonly sizeOptions = computed(() => {
    const variants = this.variants();
    if (this.product()?.type !== 'CLOTHING') {
      return variants.map(variant => ({ label: variant.sizeLabel, variant }));
    }

    const bySize = new Map(variants.map(variant => [variant.sizeLabel.trim().toUpperCase(), variant]));
    const standardSizes = this.sizeGuide()?.rows.map(row => row.size) ?? [];
    const labels = new Set([...standardSizes, ...bySize.keys()]);
    return Array.from(labels, label => ({ label, variant: bySize.get(label) }));
  });
  readonly selected = signal<ProductVariant | null>(null);
  readonly loading = signal(true);
  readonly error = signal('');
  readonly feedback = signal('');
  readonly price = computed(() => {
    const product = this.product();
    const variant = this.selected();
    return product && variant ? variantPrice(product, variant) : product?.basePrice ?? product?.price ?? null;
  });
  readonly addableStock = computed(() => {
    const variant = this.selected();
    const inCart = this.auth.getRole() === 'ROLE_CUSTOMER'
      ? this.cart.lines().find(line => line.variantId === variant?.id)?.quantity ?? 0 : 0;
    return Math.max(0, (variant?.stock ?? 0) - inCart);
  });
  quantity: number | null = 1;

  constructor(
    private readonly route: ActivatedRoute,
    private readonly router: Router,
    readonly auth: AuthService,
    private readonly products: ProductService,
    readonly cart: CartService,
    private readonly destroyRef: DestroyRef
  ) {}

  ngOnInit(): void {
    this.route.paramMap.pipe(
      switchMap(params => {
        this.loading.set(true);
        this.product.set(null);
        this.error.set('');
        this.feedback.set('');
        const id = params.get('id');
        if (!id || !/^[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}$/i.test(id)) {
          this.error.set('Không tìm thấy sản phẩm.');
          return of(null);
        }
        return this.products.getProduct(id).pipe(catchError((response: HttpErrorResponse) => {
          this.error.set(response.status === 404 ? 'Không tìm thấy sản phẩm.' : 'Không thể tải sản phẩm.');
          return of(null);
        }));
      }),
      takeUntilDestroyed(this.destroyRef)
    ).subscribe(product => {
      this.product.set(product);
      const requestedSize = this.route.snapshot.queryParamMap.get('size')?.toLowerCase();
      const variants = product?.variants ?? [];
      this.selectSize(variants.find(variant => variant.sizeLabel.toLowerCase() === requestedSize)
        ?? variants.find(variant => variant.stock > 0) ?? variants[0] ?? null);
      this.loading.set(false);
    });
  }

  selectSize(variant: ProductVariant | null): void {
    this.selected.set(variant);
    this.quantity = 1;
    this.feedback.set('');
  }

  validQuantity(): boolean {
    return this.quantity !== null && Number.isSafeInteger(this.quantity)
      && this.quantity >= 1 && this.quantity <= this.addableStock();
  }

  async addToCart(): Promise<void> {
    const product = this.product();
    const variant = this.selected();
    const buyer = this.auth.session();
    if (!product || !variant) return;
    if (!buyer) {
      const returnTo = this.router.createUrlTree(['/shop/product', product.id], {
        queryParams: this.showSizePicker() ? { size: variant.sizeLabel } : undefined
      }).toString();
      this.router.navigate(['/login'], { queryParams: { returnTo } });
      return;
    }
    if (buyer.role !== 'ROLE_CUSTOMER' || this.cart.busy() || !variant.id
        || this.quantity === null || !this.validQuantity()) return;
    this.feedback.set('');
    const added = await this.cart.add(variant.id, this.quantity);
    if (this.auth.session() !== buyer || this.product() !== product) return;

    if (added) {
      if (this.selected() === variant) this.quantity = 1;
      const dialog = this.cartSuccessDialog?.nativeElement;
      if (dialog?.isConnected && !dialog.open) dialog.showModal();
    } else if (this.selected() === variant) {
      this.feedback.set(this.cart.error() || 'Không thể thêm sản phẩm vào giỏ hàng.');
    }
  }
}
