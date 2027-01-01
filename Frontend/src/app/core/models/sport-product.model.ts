export type ProductSalesChannel = 'ONLINE' | 'POS' | 'BOTH';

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
  salesChannel?: ProductSalesChannel;
  active?: boolean;
  sellerId?: number | null;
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
  productSellerId?: number | null;
  posPrice?: number | null;
  onlinePrice?: number | null;
}

export const PRODUCT_TYPES = [
  { value: 'CLOTHING', label: 'Trang phục' },
  { value: 'BALL', label: 'Bóng' },
  { value: 'EQUIPMENT', label: 'Dụng cụ' },
  { value: 'ACCESSORY', label: 'Phụ kiện' },
  { value: 'SHOES', label: 'Giày' }
];

export function variantPrice(product: SportProduct, variant: ProductVariant): number | null {
  if (variant.onlinePrice != null) return variant.onlinePrice;
  const salePrice = product.sellerId == null
    ? product.basePrice ?? product.price ?? null
    : variant.priceOverride ?? product.basePrice ?? product.price ?? null;
  return salePrice == null ? null : roundPrice(salePrice * (product.sellerId == null ? 1.02 : 1.05));
}

export function variantPosPrice(product: SportProduct, variant: ProductVariant): number | null {
  if (variant.posPrice != null) return variant.posPrice;
  const salePrice = product.sellerId == null
    ? product.basePrice ?? product.price ?? null
    : variant.priceOverride ?? product.basePrice ?? product.price ?? null;
  return salePrice == null ? null : roundPrice(salePrice * (product.sellerId == null ? 1.02 : 1));
}

export function productOnlinePrice(product: SportProduct): number | null {
  const prices = (product.variants ?? [])
    .map(variant => variantPrice(product, variant))
    .filter((price): price is number => price != null);
  if (prices.length) return Math.min(...prices);
  const basePrice = product.basePrice ?? product.price ?? null;
  return basePrice == null ? null : roundPrice(basePrice * (product.sellerId == null ? 1.02 : 1.05));
}

function roundPrice(value: number): number {
  return Math.round((value + Number.EPSILON) * 100) / 100;
}
