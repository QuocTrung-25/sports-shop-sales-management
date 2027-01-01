import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Observable, map } from 'rxjs';
import { Order, OrderStatus } from '../../../core/models/order.model';
import { OrderPaymentService } from '../../../core/services/order-payment.service';
import { OrderService } from '../../../core/services/order.service';

@Component({
  selector: 'app-order-history',
  standalone: true,
  imports: [CurrencyPipe, DatePipe, FormsModule, RouterLink],
  templateUrl: './order-history.component.html'
})
export class OrderHistoryComponent implements OnInit {
  readonly orders = signal<Order[]>([]);
  readonly selectedOrder = signal<Order | null>(null);
  readonly loading = signal(false);
  readonly actioningId = signal<number | null>(null);
  readonly error = signal('');
  readonly notice = signal('');

  query = '';
  status = '';
  from = '';
  to = '';

  constructor(private readonly orderService: OrderService, private readonly payments: OrderPaymentService) {}

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.error.set('');
    this.orderService.searchSeller({
      channel: 'ONLINE',
      status: (this.status || undefined) as OrderStatus | undefined,
      from: this.from || undefined,
      to: this.to || undefined,
      q: this.query.trim() || undefined
    }).subscribe({
      next: orders => {
        this.orders.set(orders);
        const selected = this.selectedOrder();
        if (selected) this.selectedOrder.set(orders.find(order => order.id === selected.id) ?? null);
        this.loading.set(false);
      },
      error: err => {
        this.error.set(err?.error?.message || 'Không thể tải danh sách đơn hàng.');
        this.loading.set(false);
      }
    });
  }

  select(order: Order): void {
    this.selectedOrder.set(order);
  }

  confirm(order: Order): void {
    this.runAction(order, 'Xác nhận đơn này?',
      () => this.orderService.confirmSeller(order.id), 'Đã xác nhận đơn hàng.');
  }

  reject(order: Order): void {
    this.runAction(order, 'Từ chối đơn PENDING này?',
      () => this.orderService.rejectSeller(order.id), 'Đã từ chối đơn hàng.');
  }

  cancel(order: Order): void {
    this.runAction(order, 'Hủy đơn đã xác nhận? Tồn kho sẽ được hoàn lại.',
      () => this.orderService.cancelSeller(order.id), 'Đã hủy đơn và hoàn tồn kho.');
  }

  collectCod(order: Order): void {
    this.runAction(order, 'Xác nhận đã thu tiền COD cho đơn này?',
      () => this.payments.collectCod(order.id).pipe(map(payment => ({ ...order, paymentStatus: payment.paymentStatus }))),
      'Đã ghi nhận thanh toán.');
  }

  complete(order: Order): void {
    this.runAction(order, 'Xác nhận đã giao đơn hàng?',
      () => this.orderService.completeSeller(order.id), 'Đã hoàn tất đơn hàng.');
  }

  statusLabel(status: OrderStatus): string {
    return ({
      PENDING: 'Chờ xác nhận',
      CONFIRMED: 'Đã xác nhận',
      COMPLETED: 'Hoàn tất',
      CANCELLED: 'Đã hủy'
    })[status];
  }

  private runAction(order: Order, confirmation: string, request: () => Observable<Order>, message: string): void {
    if (!window.confirm(confirmation)) return;
    this.actioningId.set(order.id);
    this.error.set('');
    this.notice.set('');
    request().subscribe({
      next: updated => {
        this.selectedOrder.set(updated);
        this.notice.set(message);
        this.actioningId.set(null);
        this.load();
      },
      error: err => {
        this.error.set(err?.error?.detail || err?.error?.message || 'Không thể cập nhật trạng thái đơn hàng.');
        this.actioningId.set(null);
      }
    });
  }
}
