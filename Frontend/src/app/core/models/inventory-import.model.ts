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
  supplier: string;
  createdBy: string;
  totalCost: number;
  note?: string;
  createdAt: string;
  items: InventoryImportItem[];
}

export interface CreateImportItemRequest {
  variantId: number;
  quantity: number;
  unitCost: number;
}

export interface CreateImportRequest {
  supplier: string;
  note?: string;
  requestId?: string;
  items: CreateImportItemRequest[];
}
