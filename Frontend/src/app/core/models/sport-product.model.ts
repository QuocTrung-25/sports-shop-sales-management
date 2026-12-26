export interface SportProduct {
  id?: string;
  name: string;
  type: string;
  sport: string;
  size: string;
  brand: string;
  price: number;
  basePrice?: number;
  imageUrl?: string;
  description?: string;
  active?: boolean;
  variants?: ProductVariant[];
}

export interface ProductVariant {
  id?: string;
  sku: string;
  sizeLabel: string;
  priceOverride: number | null;
  stock: number;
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
