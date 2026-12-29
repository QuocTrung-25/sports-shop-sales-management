import { HttpClient, HttpHeaders, HttpParams } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { Order, OrderFilters, PosOrderRequest } from '../models/order.model';
import { PageResponse } from '../models/page.model';

@Injectable({ providedIn: 'root' })
export class OrderService {
  private readonly url = `${environment.apiUrl}/orders`;

  constructor(private readonly http: HttpClient) {}

  search(filters: OrderFilters = {}): Observable<Order[]> {
    let params = new HttpParams();
    for (const [key, value] of Object.entries(filters)) {
      if (value !== undefined && value !== null && value !== '') {
        params = params.set(key, String(value));
      }
    }
    return this.http.get<Order[]>(this.url, { params });
  }

  searchSeller(filters: OrderFilters & { page?: number; size?: number; sortBy?: string; direction?: 'asc' | 'desc' } = {}): Observable<PageResponse<Order>> {
    let params = new HttpParams();
    for (const [key, value] of Object.entries(filters)) {
      if (value !== undefined && value !== null && value !== '') params = params.set(key, String(value));
    }
    return this.http.get<PageResponse<Order>>(`${environment.apiUrl}/seller/orders`, { params });
  }

  get(id: number): Observable<Order> {
    return this.http.get<Order>(`${this.url}/${id}`);
  }

  checkoutPos(request: PosOrderRequest, idempotencyKey: string): Observable<Order> {
    return this.http.post<Order>(`${this.url}/pos`, request, {
      headers: new HttpHeaders({ 'Idempotency-Key': idempotencyKey })
    });
  }

  confirm(id: number): Observable<Order> {
    return this.http.post<Order>(`${this.url}/${id}/confirm`, {});
  }

  reject(id: number): Observable<Order> {
    return this.http.post<Order>(`${this.url}/${id}/reject`, {});
  }

  cancel(id: number): Observable<Order> {
    return this.http.post<Order>(`${this.url}/${id}/cancel`, {});
  }

  complete(id: number): Observable<Order> {
    return this.http.post<Order>(`${this.url}/${id}/complete`, {});
  }
}
