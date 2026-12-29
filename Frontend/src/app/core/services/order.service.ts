import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { CustomerOrder, CustomerOrderDetail, OnlineOrderRequest, Order } from '../models/order.model';
import { AuthService } from './auth.service';

@Injectable({ providedIn: 'root' })
export class OrderService {
  constructor(private readonly auth: AuthService) {}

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

  placeOnlineOrder(request: OnlineOrderRequest): Observable<Order> {
    const session = this.auth.session();
    return this.auth.writeWithSession<Order>('POST', '/orders', request,
      session ? this.auth.accountHeaders(session) : undefined);
  }
}
