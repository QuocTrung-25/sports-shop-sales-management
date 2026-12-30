export interface CartLine {
  id: number;
  productId: number;
  variantId: number;
  productName: string;
  imageUrl: string | null;
  sizeLabel: string;
  unitPrice: number | null;
  stock: number;
  quantity: number;
  lineTotal: number;
  selected: boolean;
}

export interface CartResponse {
  items: CartLine[];
}
