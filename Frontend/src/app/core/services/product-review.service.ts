import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { environment } from '../../../environments/environment';
import { CustomerOrder } from '../models/order.model';
import { ProductReview, ReviewProduct, ReviewProductId } from '../models/product-review.model';
import { AuthService } from './auth.service';

@Injectable({ providedIn: 'root' })
export class ProductReviewService {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);

  getProductReviews(productId: ReviewProductId) {
    return this.http.get<ProductReview[]>(`${environment.apiUrl}/products/${encodeURIComponent(productId)}/reviews`);
  }

  getReviewProducts(orderId: CustomerOrder['id']) {
    const session = this.auth.session();
    return this.auth.getWithSession<ReviewProduct[]>(`/orders/${encodeURIComponent(orderId)}/review-products`,
      session ? this.auth.accountHeaders(session) : undefined);
  }

  createReview(orderId: CustomerOrder['id'], productId: ReviewProductId, rating: number, comment: string) {
    const session = this.auth.session();
    return this.auth.writeWithSession<ProductReview>('POST', `/orders/${encodeURIComponent(orderId)}/reviews`,
      { productId, rating, comment }, session ? this.auth.accountHeaders(session) : undefined);
  }
}
