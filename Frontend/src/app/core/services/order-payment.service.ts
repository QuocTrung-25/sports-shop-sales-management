import { Injectable, inject } from '@angular/core';
import { CustomerOrder, OnlineOrderRequest, OrderPaymentStatus, OrderStatus } from '../models/order.model';
import { AuthService } from './auth.service';

export interface SepayCheckout {
  url: string;
  fields: Record<string, string>;
}

export type SepayQrMethod = 'BANK_TRANSFER' | 'NAPAS_BANK_TRANSFER';

export interface SepayCheckoutResult {
  checkoutId: string;
  paymentStatus: OrderPaymentStatus | 'CANCELLED';
  orderId: CustomerOrder['id'] | null;
  checkout: SepayCheckout | null;
}

export interface SellerPaymentResult {
  paymentStatus: OrderPaymentStatus;
  orderStatus: OrderStatus;
  paymentConfirmedBy: number | null;
  paymentConfirmedAt: string | null;
  checkout: SepayCheckout | null;
}

@Injectable({ providedIn: 'root' })
export class OrderPaymentService {
  private readonly auth = inject(AuthService);

  startCheckout(order: OnlineOrderRequest, paymentMethod: SepayQrMethod) {
    const session = this.auth.session();
    return this.auth.writeWithSession<SepayCheckoutResult>('POST', '/payments/sepay/checkouts',
      { order, paymentMethod }, session ? this.auth.accountHeaders(session) : undefined);
  }

  checkCheckout(invoice: string) {
    const session = this.auth.session();
    return this.auth.writeWithSession<SepayCheckoutResult>('POST',
      `/payments/sepay/checkouts/${encodeURIComponent(invoice)}/check`, {},
      session ? this.auth.accountHeaders(session) : undefined);
  }

  sepay(id: CustomerOrder['id'], action: 'check' | SepayQrMethod) {
    const path = `/orders/${encodeURIComponent(id)}/payments/sepay`;
    const session = this.auth.session();
    return this.auth.writeWithSession<{ paymentStatus: OrderPaymentStatus; checkout: SepayCheckout | null }>(
      'POST', action === 'check' ? path + '/check' : path,
      action === 'check' ? {} : { paymentMethod: action }, session ? this.auth.accountHeaders(session) : undefined);
  }

  collectCod(id: CustomerOrder['id']) {
    const session = this.auth.session();
    return this.auth.writeWithSession<SellerPaymentResult>(
      'POST', `/seller/orders/${encodeURIComponent(id)}/collect-cod`, {},
      session ? this.auth.accountHeaders(session) : undefined);
  }

  startPosTransfer(id: number, paymentMethod: SepayQrMethod = 'BANK_TRANSFER') {
    const session = this.auth.session();
    return this.auth.writeWithSession<SellerPaymentResult>(
      'POST', `/seller/orders/${encodeURIComponent(id)}/payments/sepay`, { paymentMethod },
      session ? this.auth.accountHeaders(session) : undefined);
  }

  checkSellerTransfer(id: number) {
    const session = this.auth.session();
    return this.auth.writeWithSession<SellerPaymentResult>(
      'POST', `/seller/orders/${encodeURIComponent(id)}/payments/sepay/check`, {},
      session ? this.auth.accountHeaders(session) : undefined);
  }

  openCheckout(checkout: SepayCheckout): void {
    const form = document.createElement('form');
    form.method = 'POST';
    form.action = checkout.url;
    form.hidden = true;
    for (const [name, value] of Object.entries(checkout.fields)) {
      const input = document.createElement('input');
      input.type = 'hidden';
      input.name = name;
      input.value = value;
      form.append(input);
    }
    document.body.append(form);
    form.submit();
    form.remove();
  }
}
