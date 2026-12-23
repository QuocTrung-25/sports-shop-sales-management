import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import { SportProduct } from '../models/sport-product.model';

export interface SportOption {
  id: number;
  name: string;
}

@Injectable({ providedIn: 'root' })
export class ProductService {

  constructor(private readonly http: HttpClient) {}

  getProducts(): Observable<SportProduct[]> {
    return this.http.get<SportProduct[]>(`${environment.apiUrl}/products`);
  }

  getProduct(id: number): Observable<SportProduct> {
    return this.http.get<SportProduct>(`${environment.apiUrl}/products/${id}`);
  }

  getSports(): Observable<SportOption[]> {
    return this.http.get<SportOption[]>(`${environment.apiUrl}/sports`);
  }

  search(filters: Record<string, string>): Observable<SportProduct[]> {
    const params = Object.fromEntries(
      Object.entries(filters).filter(([, value]) => value && value.trim() !== '')
    );
    return this.http.get<SportProduct[]>(`${environment.apiUrl}/products`, { params });
  }

  createProduct(product: SportProduct): Observable<SportProduct> {
    return this.http.post<SportProduct>(`${environment.apiUrl}/products`, product);
  }

  updateProduct(id: number, product: SportProduct): Observable<SportProduct> {
    return this.http.put<SportProduct>(`${environment.apiUrl}/products/${id}`, product);
  }

  deleteProduct(id: number): Observable<void> {
    return this.http.delete<void>(`${environment.apiUrl}/products/${id}`);
  }
}
