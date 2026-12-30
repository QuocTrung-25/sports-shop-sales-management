import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import { SportProduct } from '../models/sport-product.model';
import { PageResponse } from '../models/page.model';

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

  getBestSellers(): Observable<SportProduct[]> {
    return this.http.get<SportProduct[]>(`${environment.apiUrl}/products/best-sellers`);
  }

  getNewArrivals(): Observable<SportProduct[]> {
    return this.http.get<SportProduct[]>(`${environment.apiUrl}/products/new-arrivals`);
    }

  getBrands(): Observable<string[]> {
    return this.http.get<string[]>(`${environment.apiUrl}/brands`);
  }

  search(filters: Record<string, string | number | string[] | null | undefined>): Observable<SportProduct[]> {
    const params = Object.fromEntries(Object.entries(filters).flatMap(([key, value]) => {
      const values = (Array.isArray(value) ? value : [value])
        .filter(item => item != null)
        .map(item => String(item).trim())
        .filter(Boolean);
      return values.length ? [[key, values]] : [];
    }));
    return this.http.get<SportProduct[]>(`${environment.apiUrl}/products`, { params });
  }

  searchSellerPage(filters: Record<string, string | number | null | undefined>): Observable<PageResponse<SportProduct>> {
    const params = Object.fromEntries(Object.entries(filters).flatMap(([key, value]) => {
      if (value == null || value === '') return [];
      return [[key, String(value)]];
    }));
    return this.http.get<PageResponse<SportProduct>>(`${environment.apiUrl}/seller/products`, { params });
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
