export interface SportProduct {
  id?: number;
  name: string;
  type: string;
  sport: string;
  size?: string;
  brand: string;
  price?: number;
  basePrice: number;
  imageUrl?: string;
  description?: string;
  active?: boolean;
  quantitySold?: number;
  variants?: ProductVariant[];
}

export interface ProductVariant {
  id?: number;
  sku: string;
  sizeLabel: string;
  priceOverride: number | null;
  stock: number;
  productId?: number;
  productName?: string;
  productBrand?: string;
  productBasePrice?: number;
}
