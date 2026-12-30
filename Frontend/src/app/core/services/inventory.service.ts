import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { CreateImportRequest, InventoryImport } from '../models/inventory-import.model';
import {
  CreateInventorySupplierRequest,
  InventorySupplier,
  SupplierProduct,
  SupplierProductOption
} from '../models/inventory-supplier.model';
import { ProductVariant } from '../models/sport-product.model';

export interface LowStockItem {
  variantId: number;
  sku: string;
  productName: string;
  sizeLabel: string;
  quantity: number;
  minStockThreshold: number;
}

@Injectable({ providedIn: 'root' })
export class InventoryService {
  constructor(private readonly http: HttpClient) {}

  getInventory(): Observable<ProductVariant[]> {
    return this.http.get<ProductVariant[]>(`${environment.apiUrl}/inventory`);
  }

  getProductInventory(productId: number): Observable<ProductVariant[]> {
    return this.http.get<ProductVariant[]>(`${environment.apiUrl}/inventory/product/${productId}`);
  }

  getVariantInventory(variantId: number): Observable<ProductVariant> {
    return this.http.get<ProductVariant>(`${environment.apiUrl}/inventory/${variantId}`);
  }

  updateStock(variantId: number, stock: number): Observable<ProductVariant> {
    return this.http.put<ProductVariant>(`${environment.apiUrl}/inventory/${variantId}`, null, {
      params: { stock: String(stock) }
    });
  }

  getImports(): Observable<InventoryImport[]> {
    return this.http.get<InventoryImport[]>(`${environment.apiUrl}/inventory-imports`);
  }

  getImportSuppliers(): Observable<string[]> {
    return this.http.get<string[]>(`${environment.apiUrl}/admin/imports/suppliers`);
  }

  getSuppliers(): Observable<InventorySupplier[]> {
    return this.http.get<InventorySupplier[]>(`${environment.apiUrl}/admin/suppliers`);
  }

  createSupplier(request: CreateInventorySupplierRequest): Observable<InventorySupplier> {
    return this.http.post<InventorySupplier>(`${environment.apiUrl}/admin/suppliers`, request);
  }

  getAvailableSupplierProducts(): Observable<SupplierProductOption[]> {
    return this.http.get<SupplierProductOption[]>(`${environment.apiUrl}/admin/suppliers/products`);
  }

  getSupplierProducts(supplierId: number): Observable<SupplierProduct[]> {
    return this.http.get<SupplierProduct[]>(`${environment.apiUrl}/admin/suppliers/${supplierId}/products`);
  }

  addProductToSupplier(supplierId: number, productId: number): Observable<void> {
    return this.http.post<void>(`${environment.apiUrl}/admin/suppliers/${supplierId}/products`, { productId });
  }

  getLowStock(): Observable<LowStockItem[]> {
    return this.http.get<LowStockItem[]>(`${environment.apiUrl}/admin/inventory/low-stock`);
  }

  getImport(id: number): Observable<InventoryImport> {
    return this.http.get<InventoryImport>(`${environment.apiUrl}/inventory-imports/${id}`);
  }

  createImport(request: CreateImportRequest, idempotencyKey?: string): Observable<InventoryImport> {
    const headers = idempotencyKey
      ? new HttpHeaders({ 'Idempotency-Key': idempotencyKey })
      : undefined;
    return this.http.post<InventoryImport>(`${environment.apiUrl}/admin/imports`, request, { headers });
  }
}
