import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Order, OrderChannel, OrderStatus } from '../../../core/models/order.model';
import { OrderService } from '../../../core/services/order.service';

@Component({
  selector: 'app-seller-sales-history',
  standalone: true,
  imports: [CurrencyPipe, DatePipe, FormsModule],
  templateUrl: './seller-sales-history.component.html'
})
export class SellerSalesHistoryComponent implements OnInit {
  readonly orders = signal<Order[]>([]);
  readonly selectedOrder = signal<Order | null>(null);
  readonly loading = signal(false);
  readonly error = signal('');

  query = '';
  channel: OrderChannel | '' = '';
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
    this.orderService.searchSellerHistory({
      channel: this.channel || undefined,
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
        this.error.set(err?.error?.detail || err?.error?.message || 'Không thể tải lịch sử bán hàng.');
        this.loading.set(false);
      }
    });
  }

  toggle(order: Order): void {
    this.selectedOrder.set(this.selectedOrder()?.id === order.id ? null : order);
  }

  statusLabel(status: OrderStatus): string {
    return ({
      PENDING: 'Chờ xác nhận',
      CONFIRMED: 'Đã xác nhận',
      COMPLETED: 'Hoàn tất',
      CANCELLED: 'Đã hủy'
    })[status];
  }

  channelLabel(channel: OrderChannel): string {
    return channel === 'ONLINE' ? 'Online' : 'Tại quầy';
  }
}
