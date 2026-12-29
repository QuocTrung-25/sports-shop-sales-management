import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, DestroyRef, OnInit, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { finalize } from 'rxjs';
import { CustomerOrder } from '../../../core/models/order.model';
import { AuthService } from '../../../core/services/auth.service';
import { OrderPaymentService } from '../../../core/services/order-payment.service';
import { NavbarComponent } from '../../../shared/components/navbar/navbar.component';

@Component({
  selector: 'app-seller-online-orders',
  standalone: true,
  imports: [NavbarComponent, CurrencyPipe, DatePipe],
  templateUrl: './online-orders.component.html'
})
export class SellerOnlineOrdersComponent implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly payments = inject(OrderPaymentService);
  private readonly destroy = inject(DestroyRef);

  readonly orders = signal<CustomerOrder[]>([]);
  readonly busy = signal(false);
  readonly error = signal('');
  readonly statusLabels = {
    PENDING: 'Chờ xác nhận', CONFIRMED: 'Đã xác nhận', COMPLETED: 'Hoàn tất', CANCELLED: 'Đã hủy'
  };

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    if (this.busy()) return;
    this.error.set('');
    this.busy.set(true);
    this.auth.getWithSession<CustomerOrder[]>('/seller/orders').pipe(
      takeUntilDestroyed(this.destroy), finalize(() => this.busy.set(false))
    ).subscribe({
      next: orders => this.orders.set(orders),
      error: response => this.error.set(response.error?.detail || 'Không thể tải đơn hàng.')
    });
  }

  change(order: CustomerOrder, action: 'confirm' | 'collect' | 'complete'): void {
    if (this.busy()) return;
    if (action === 'collect' && !window.confirm('Xác nhận đã thu tiền của khách?')) return;

    this.busy.set(true);
    this.error.set('');
    const call = action === 'collect' ? this.payments.collectCod(order.id)
      : this.auth.writeWithSession<CustomerOrder>('POST', `/seller/orders/${encodeURIComponent(order.id)}/${action}`, {});
    call.pipe(takeUntilDestroyed(this.destroy), finalize(() => this.busy.set(false))).subscribe({
      next: update => this.orders.update(list => list.map(item => item.id === order.id ? { ...item, ...update } : item)),
      error: response => this.error.set(response.error?.detail || 'Không thể cập nhật đơn hàng.')
    });
  }
}
