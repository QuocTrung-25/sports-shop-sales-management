import { DatePipe } from '@angular/common';
import { Component, DestroyRef, OnInit, inject, input, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { finalize } from 'rxjs';
import { ProductReview, ReviewProductId } from '../../../../core/models/product-review.model';
import { ProductReviewService } from '../../../../core/services/product-review.service';

@Component({
  selector: 'app-product-reviews',
  standalone: true,
  imports: [DatePipe],
  templateUrl: './product-reviews.component.html',
  styles: [`.review-comment { white-space: pre-wrap; overflow-wrap: anywhere; }`]
})
export class ProductReviewsComponent implements OnInit {
  private readonly api = inject(ProductReviewService);
  private readonly destroyRef = inject(DestroyRef);

  readonly productId = input.required<ReviewProductId>();
  readonly reviews = signal<ProductReview[]>([]);
  readonly loading = signal(false);
  readonly error = signal(false);
  readonly stars = [1, 2, 3, 4, 5];

  ngOnInit(): void {
    this.loadReviews();
  }

  loadReviews(): void {
    this.loading.set(true);
    this.error.set(false);
    this.api.getProductReviews(this.productId()).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.loading.set(false))
    ).subscribe({
      next: reviews => this.reviews.set(reviews),
      error: () => this.error.set(true)
    });
  }
}
