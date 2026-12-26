import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { OnlineOrderRequest, Order } from '../models/order.model';
import { AuthService } from './auth.service';

@Injectable({ providedIn: 'root' })
export class OrderService {
  constructor(private readonly auth: AuthService) {}

  placeOnlineOrder(request: OnlineOrderRequest): Observable<Order> {
    const session = this.auth.session();
    return this.auth.writeWithSession<Order>('POST', '/orders', request,
      session ? this.auth.accountHeaders(session) : undefined);
  }
}
