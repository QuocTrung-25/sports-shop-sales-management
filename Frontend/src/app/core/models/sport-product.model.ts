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

export const PRODUCT_TYPES = [
  { value: 'CLOTHING', label: 'Trang phục' },
  { value: 'BALL', label: 'Bóng' },
  { value: 'EQUIPMENT', label: 'Dụng cụ' },
  { value: 'ACCESSORY', label: 'Phụ kiện' },
  { value: 'SHOES', label: 'Giày' }
];

export function variantPrice(product: SportProduct, variant: ProductVariant): number | null {
  return variant.priceOverride ?? product.basePrice ?? product.price ?? null;
}
