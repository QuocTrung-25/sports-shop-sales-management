import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable, map } from 'rxjs';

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

  getSellerProducts(channel?: 'ONLINE' | 'POS'): Observable<SportProduct[]> {
    return this.http.get<SportProduct[]>(`${environment.apiUrl}/seller/products`,
      channel ? { params: { channel } } : {});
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

  createProduct(product: SportProduct): Observable<SportProduct> {
    return this.http.post<SportProduct>(`${environment.apiUrl}/products`, product);
  }

  createSellerProduct(product: SportProduct): Observable<SportProduct> {
    return this.http.post<SportProduct>(`${environment.apiUrl}/seller/products`, product);
  }

  updateSellerProduct(id: number, product: SportProduct): Observable<SportProduct> {
    return this.http.put<SportProduct>(`${environment.apiUrl}/seller/products/${id}`, product);
  }

  deactivateSellerProduct(id: number): Observable<void> {
    return this.http.delete<void>(`${environment.apiUrl}/seller/products/${id}`);
  }

  uploadImage(image: File): Observable<{ imageUrl: string }> {
    const form = new FormData();
    form.append('image', image);
    const baseUrl = environment.apiUrl.replace(/\/api\/?$/, '');
    return this.http.post<{ imageUrl: string }>(`${environment.apiUrl}/uploads/images`, form).pipe(
      map(response => ({
        ...response,
        imageUrl: response.imageUrl.startsWith('http') ? response.imageUrl : `${baseUrl}${response.imageUrl}`
      }))
    );
  }

  updateProduct(id: number, product: SportProduct): Observable<SportProduct> {
    return this.http.put<SportProduct>(`${environment.apiUrl}/products/${id}`, product);
  }

  deleteProduct(id: number): Observable<void> {
    return this.http.delete<void>(`${environment.apiUrl}/products/${id}`);
  }
}
