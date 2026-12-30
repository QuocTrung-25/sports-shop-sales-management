export interface InventorySupplier {
  id: number;
  name: string;
  phone: string | null;
  email: string | null;
  address: string | null;
}

export interface CreateInventorySupplierRequest {
  name: string;
  phone?: string;
  email?: string;
  address?: string;
}

export interface SupplierProductOption {
  id: number;
  name: string;
  brand: string;
}

export interface SupplierProduct {
  id: number;
  name: string;
  brand: string;
  variants: SupplierProductVariant[];
}

export interface SupplierProductVariant {
  id: number;
  sku: string;
  sizeLabel: string;
  stock: number;
  basePrice: number;
}
