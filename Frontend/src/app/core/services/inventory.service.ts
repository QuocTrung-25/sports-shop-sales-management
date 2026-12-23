import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { CreateImportRequest, InventoryImport } from '../models/inventory-import.model';
import { ProductVariant } from '../models/sport-product.model';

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

  getImport(id: number): Observable<InventoryImport> {
    return this.http.get<InventoryImport>(`${environment.apiUrl}/inventory-imports/${id}`);
  }

  createImport(request: CreateImportRequest, idempotencyKey?: string): Observable<InventoryImport> {
    const headers = idempotencyKey
      ? new HttpHeaders({ 'Idempotency-Key': idempotencyKey })
      : undefined;
    return this.http.post<InventoryImport>(`${environment.apiUrl}/inventory-imports`, request, { headers });
  }
}
