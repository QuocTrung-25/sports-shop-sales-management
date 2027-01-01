import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Observable, map } from 'rxjs';

import { Order, OrderStatus } from '../../core/models/order.model';
import { OrderService } from '../../core/services/order.service';

@Component({
  selector: 'app-admin-unassigned-orders',
  standalone: true,
  imports: [CurrencyPipe, DatePipe, FormsModule, RouterLink],
  templateUrl: './admin-unassigned-orders.component.html'
})
export class AdminUnassignedOrdersComponent implements OnInit {
  readonly orders = signal<Order[]>([]);
  readonly selectedOrder = signal<Order | null>(null);
  readonly loading = signal(false);
  readonly actioningId = signal<number | null>(null);
  readonly error = signal('');
  readonly notice = signal('');

  query = '';
  status: OrderStatus | '' = '';
  from = '';
  to = '';

  constructor(private readonly orderService: OrderService) {}

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.error.set('');
    this.orderService.searchAdminUnassignedOrders({
      status: this.status || undefined,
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
        this.error.set(err?.error?.detail || err?.error?.message || 'Không thể tải đơn hàng chưa có gian hàng.');
        this.loading.set(false);
      }
    });
  }

  select(order: Order): void {
    this.selectedOrder.set(order);
  }

  confirm(order: Order): void {
    this.runAction(order, 'Xác nhận đơn này?', () => this.orderService.confirmUnassignedOrder(order.id),
      'Đã xác nhận đơn hàng.');
  }

  reject(order: Order): void {
    this.runAction(order, 'Từ chối đơn hàng này?', () => this.orderService.rejectUnassignedOrder(order.id),
      'Đã từ chối đơn hàng.');
  }

  cancel(order: Order): void {
    this.runAction(order, 'Hủy đơn và hoàn lại tồn kho?', () => this.orderService.cancelUnassignedOrder(order.id),
      'Đã hủy đơn và hoàn tồn kho.');
  }

  collectCod(order: Order): void {
    this.runAction(order, 'Xác nhận đã thu tiền COD?', () =>
      this.orderService.collectUnassignedCod(order.id).pipe(
        map(payment => ({ ...order, paymentStatus: payment.paymentStatus }))
      ), 'Đã ghi nhận thanh toán.');
  }

  complete(order: Order): void {
    this.runAction(order, 'Xác nhận đơn đã giao?', () => this.orderService.completeUnassignedOrder(order.id),
      'Đã hoàn tất đơn hàng.');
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
