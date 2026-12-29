import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import { SportProduct } from '../models/sport-product.model';
import { AuthService } from './auth.service';

interface ProductFilters {
  name?: string;
  type?: string;
  sport?: string;
  brand?: string | string[];
  size?: string;
  minPrice?: number | null;
  maxPrice?: number | null;
}

@Injectable({ providedIn: 'root' })
export class ProductService {

  constructor(private readonly http: HttpClient, private readonly auth: AuthService) {}

  getProducts(): Observable<SportProduct[]> {
    return this.search({});
  }

  getBestSellers(): Observable<SportProduct[]> {
    return this.http.get<SportProduct[]>(`${environment.apiUrl}/products/best-sellers`);
  }

  getNewArrivals(): Observable<SportProduct[]> {
    return this.http.get<SportProduct[]>(`${environment.apiUrl}/products/new-arrivals`);
  }

  getSports(): Observable<string[]> {
    return this.http.get<string[]>(`${environment.apiUrl}/sports`);
  }

  getBrands(): Observable<string[]> {
    return this.http.get<string[]>(`${environment.apiUrl}/brands`);
  }

  getProduct(id: string): Observable<SportProduct> {
    return this.http.get<SportProduct>(`${environment.apiUrl}/products/${id}`);
  }

  search(filters: ProductFilters): Observable<SportProduct[]> {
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
    return this.auth.postWithSession<SportProduct>('/products', product);
  }
}
