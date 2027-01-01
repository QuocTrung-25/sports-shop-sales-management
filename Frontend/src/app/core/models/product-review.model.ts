import { SportProduct } from './sport-product.model';

export type ReviewProductId = NonNullable<SportProduct['id']>;

export interface ReviewProduct {
  productId: ReviewProductId;
  productName: string;
  reviewed: boolean;
}

export interface ProductReview {
  id: number;
  username: string;
  rating: number;
  comment: string;
  createdAt: string;
}
