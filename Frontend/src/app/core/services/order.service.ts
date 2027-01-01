import { HttpClient, HttpHeaders, HttpParams } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { AuthService } from './auth.service';
import { CustomerOrder, CustomerOrderDetail, OnlineOrder, OnlineOrderRequest, Order, OrderFilters, OrderPaymentStatus, PosOrderRequest } from '../models/order.model';

@Injectable({ providedIn: 'root' })
export class OrderService {
  private readonly url = `${environment.apiUrl}/orders`;

  getMyOrders(): Observable<CustomerOrder[]> {
    const session = this.auth.session();
    return this.auth.getWithSession<CustomerOrder[]>('/orders/me',
      session ? this.auth.accountHeaders(session) : undefined);
  }

  getMyOrder(id: CustomerOrder['id']): Observable<CustomerOrderDetail> {
    const session = this.auth.session();
    return this.auth.getWithSession<CustomerOrderDetail>(`/orders/${encodeURIComponent(id)}`,
      session ? this.auth.accountHeaders(session) : undefined);
  }

  cancelMyOrder(id: CustomerOrder['id']): Observable<CustomerOrder> {
    const session = this.auth.session();
    return this.auth.writeWithSession<CustomerOrder>('PATCH', `/orders/${encodeURIComponent(id)}/cancel`, {},
      session ? this.auth.accountHeaders(session) : undefined);
  }

  constructor(private readonly http: HttpClient, private readonly auth: AuthService) {}

  placeOnlineOrder(request: OnlineOrderRequest): Observable<OnlineOrder> {
    const session = this.auth.session();
    return this.auth.writeWithSession<OnlineOrder>('POST', '/orders', request,
      session ? this.auth.accountHeaders(session) : undefined);
  }

  search(filters: OrderFilters = {}): Observable<Order[]> {
    let params = new HttpParams();
    for (const [key, value] of Object.entries(filters)) {
      if (value !== undefined && value !== null && value !== '') {
        params = params.set(key, String(value));
      }
    }
    return this.http.get<Order[]>(this.url, { params });
  }

  searchSeller(filters: OrderFilters = {}): Observable<Order[]> {
    let params = new HttpParams();
    for (const [key, value] of Object.entries(filters)) {
      if (value !== undefined && value !== null && value !== '') {
        params = params.set(key, String(value));
      }
    }
    return this.http.get<Order[]>(`${environment.apiUrl}/seller/orders`, { params });
  }

  searchSellerHistory(filters: OrderFilters = {}): Observable<Order[]> {
    let params = new HttpParams();
    for (const [key, value] of Object.entries(filters)) {
      if (value !== undefined && value !== null && value !== '') {
        params = params.set(key, String(value));
      }
    }
    return this.http.get<Order[]>(this.url, { params });
  }

  searchAdminUnassignedOrders(filters: OrderFilters = {}): Observable<Order[]> {
    let params = new HttpParams();
    for (const [key, value] of Object.entries(filters)) {
      if (value !== undefined && value !== null && value !== '') {
        params = params.set(key, String(value));
      }
    }
    return this.http.get<Order[]>(`${environment.apiUrl}/admin/orders/unassigned`, { params });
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

  confirmSeller(id: number): Observable<Order> {
    return this.http.post<Order>(`${environment.apiUrl}/seller/orders/${id}/confirm`, {});
  }

  reject(id: number): Observable<Order> {
    return this.http.post<Order>(`${this.url}/${id}/reject`, {});
  }

  rejectSeller(id: number): Observable<Order> {
    return this.http.post<Order>(`${environment.apiUrl}/seller/orders/${id}/reject`, {});
  }

  cancel(id: number): Observable<Order> {
    return this.http.post<Order>(`${this.url}/${id}/cancel`, {});
  }

  cancelSeller(id: number): Observable<Order> {
    return this.http.post<Order>(`${environment.apiUrl}/seller/orders/${id}/cancel`, {});
  }

  complete(id: number): Observable<Order> {
    return this.http.post<Order>(`${this.url}/${id}/complete`, {});
  }

  completeSeller(id: number): Observable<Order> {
    return this.http.post<Order>(`${environment.apiUrl}/seller/orders/${id}/complete`, {});
  }

  confirmUnassignedOrder(id: number): Observable<Order> {
    return this.http.post<Order>(`${environment.apiUrl}/admin/orders/unassigned/${id}/confirm`, {});
  }

  rejectUnassignedOrder(id: number): Observable<Order> {
    return this.http.post<Order>(`${environment.apiUrl}/admin/orders/unassigned/${id}/reject`, {});
  }

  cancelUnassignedOrder(id: number): Observable<Order> {
    return this.http.post<Order>(`${environment.apiUrl}/admin/orders/unassigned/${id}/cancel`, {});
  }

  completeUnassignedOrder(id: number): Observable<Order> {
    return this.http.post<Order>(`${environment.apiUrl}/admin/orders/unassigned/${id}/complete`, {});
  }

  collectUnassignedCod(id: number): Observable<{ paymentStatus: OrderPaymentStatus }> {
    return this.http.post<{ paymentStatus: OrderPaymentStatus }>(
      `${environment.apiUrl}/admin/orders/unassigned/${id}/collect-cod`, {});
  }
}
