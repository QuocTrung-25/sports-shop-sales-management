import { Injectable, inject } from '@angular/core';
import { OrderConversation, OrderMessage, OrderSupportHistory, SupportOrder } from '../models/order-support.model';
import { AuthService } from './auth.service';

@Injectable({ providedIn: 'root' })
export class OrderSupportService {
  private readonly auth = inject(AuthService);

  inbox() {
    return this.auth.getWithSession<OrderConversation[]>('/seller/order-support', this.accountHeaders());
  }

  history(id: SupportOrder['id'], staff: boolean) {
    return this.auth.getWithSession<OrderSupportHistory>(this.path(id, staff), this.accountHeaders());
  }

  send(id: SupportOrder['id'], staff: boolean, content: string) {
    return this.auth.writeWithSession<OrderMessage>('POST', this.path(id, staff), { content }, this.accountHeaders());
  }

  private path(id: SupportOrder['id'], staff: boolean): string {
    return (staff ? '/seller/order-support/' : '/orders/') + encodeURIComponent(id) + '/messages';
  }

  private accountHeaders() {
    const account = this.auth.session();
    return account ? this.auth.accountHeaders(account) : undefined;
  }
}
