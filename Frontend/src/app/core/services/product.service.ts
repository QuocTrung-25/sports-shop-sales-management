import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import { SportProduct } from '../models/sport-product.model';

@Injectable({ providedIn: 'root' })
export class ProductService {

  constructor(private readonly http: HttpClient) {}

  getProducts(): Observable<SportProduct[]> {
    return this.http.get<SportProduct[]>(`${environment.apiUrl}/products`);
  }

  createProduct(product: SportProduct): Observable<SportProduct> {
    return this.http.post<SportProduct>(`${environment.apiUrl}/products`, product);
  }
}
