import { HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, ElementRef, ViewChild, computed, inject, input, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { finalize } from 'rxjs';
import { CustomerOrder } from '../../../../core/models/order.model';
import { ReviewProduct } from '../../../../core/models/product-review.model';
import { AuthService } from '../../../../core/services/auth.service';
import { ProductReviewService } from '../../../../core/services/product-review.service';

@Component({
  selector: 'app-order-review',
  standalone: true,
  imports: [FormsModule],
  templateUrl: './order-review.component.html',
  styles: [`
    dialog { width: min(30rem, calc(100% - 2rem)); }
    dialog::backdrop { background: rgb(0 0 0 / 40%); }
  `]
})
export class OrderReviewComponent {
  @ViewChild('reviewDialog') private dialog!: ElementRef<HTMLDialogElement>;
  private readonly api = inject(ProductReviewService);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);

  readonly orderId = input.required<CustomerOrder['id']>();
  readonly orderCode = input.required<string>();
  readonly products = signal<ReviewProduct[] | null>(null);
  readonly available = computed(() => this.products()?.filter(product => !product.reviewed) ?? []);
  readonly loading = signal(false);
  readonly saving = signal(false);
  readonly loadError = signal('');
  readonly saveError = signal('');
  readonly notice = signal('');
  readonly ratings = [
    { value: 5, label: 'Rất tốt' },
    { value: 4, label: 'Tốt' },
    { value: 3, label: 'Tạm' },
    { value: 2, label: 'Kém' },
    { value: 1, label: 'Rất tệ' }
  ];

  selectedProduct: ReviewProduct | null = null;
  rating: number | null = null;
  comment = '';

  open(): void {
    this.notice.set('');
    this.loadProducts();
  }

  loadProducts(): void {
    const buyer = this.auth.session();
    if (!buyer || this.loading()) return;

    this.loading.set(true);
    this.loadError.set('');
    this.products.set(null);
    this.api.getReviewProducts(this.orderId()).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.loading.set(false))
    ).subscribe({
      next: products => {
        if (this.auth.session() !== buyer) return;
        this.products.set(products);
        const available = this.available();
        if (available.length === 1) this.review(available[0]);
      },
      error: (error: HttpErrorResponse) => {
        if (this.auth.session() !== buyer || this.redirectIfExpired(error)) return;
        this.loadError.set(error.error?.detail || 'Không thể tải sản phẩm trong đơn. Vui lòng thử lại.');
      }
    });
  }

  review(product: ReviewProduct): void {
    this.selectedProduct = product;
    this.rating = null;
    this.comment = '';
    this.saveError.set('');
    this.dialog.nativeElement.showModal();
  }

  submit(): void {
    const buyer = this.auth.session();
    const product = this.selectedProduct;
    if (!buyer || !product || this.rating === null || this.saving()) return;

    this.saveError.set('');
    this.saving.set(true);
    this.api.createReview(this.orderId(), product.productId, this.rating, this.comment).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.saving.set(false))
    ).subscribe({
      next: () => {
        if (this.auth.session() !== buyer) return;
        this.products.update(products => products?.map(item =>
          item.productId === product.productId ? { ...item, reviewed: true } : item) ?? null);
        this.notice.set('Đã gửi đánh giá.');
        this.dialog.nativeElement.close();
      },
      error: (error: HttpErrorResponse) => {
        if (this.auth.session() !== buyer || this.redirectIfExpired(error)) return;
        this.saveError.set(error.error?.detail || 'Không thể gửi đánh giá. Vui lòng thử lại.');
      }
    });
  }

  private redirectIfExpired(error: HttpErrorResponse): boolean {
    if (error.status !== 401) return false;
    this.dialog.nativeElement.close();
    this.auth.clearSession();
    void this.router.navigate(['/login'], { queryParams: { returnTo: '/account/orders' } });
    return true;
  }
}
