export interface InventoryImportItem {
  id?: number;
  variantId: number;
  sku?: string;
  sizeLabel?: string;
  productName?: string;
  quantity: number;
  unitCost: number;
  subtotal?: number;
  newStock?: number;
}

export interface InventoryImport {
  id: number;
  importCode: string;
  supplierId?: number | null;
  supplier: string;
  createdBy: string;
  totalCost: number;
  note?: string;
  createdAt: string;
  items: InventoryImportItem[];
}

export interface NewImportProductRequest {
  name: string;
  brand: string;
  sportId: number;
  category: string;
  basePrice: number;
  sizeLabel: string;
  priceOverride?: number | null;
  minStockThreshold: number;
  imageUrl: string;
}

export type CreateImportItemRequest =
  | {
      mode: 'EXISTING';
      variantId: number;
      quantity: number;
      unitCost: number;
    }
  | {
      mode: 'NEW';
      newProduct: NewImportProductRequest;
      quantity: number;
      unitCost: number;
    };

export interface CreateImportRequest {
  supplierId: number;
  note?: string;
  requestId?: string;
  items: CreateImportItemRequest[];
}
