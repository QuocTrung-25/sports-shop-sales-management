import { Component, OnInit, computed, signal } from '@angular/core';
import { CurrencyPipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { Order } from '../../core/models/order.model';
import { AuthService } from '../../core/services/auth.service';
import { OrderService } from '../../core/services/order.service';

@Component({
  selector: 'app-seller-dashboard',
  standalone: true,
  imports: [CurrencyPipe, RouterLink],
  templateUrl: './seller-dashboard.component.html'
})
export class SellerDashboardComponent implements OnInit {
  readonly orders = signal<Order[]>([]);
  readonly loading = signal(true);
  readonly error = signal('');
  readonly pendingCount = computed(() => this.orders().filter(order => order.status === 'PENDING').length);
  readonly confirmedCount = computed(() => this.orders().filter(order => order.status === 'CONFIRMED').length);
  readonly pendingOrders = computed(() => this.orders().filter(order => order.status === 'PENDING').slice(0, 5));

  constructor(private readonly orderService: OrderService, private readonly auth: AuthService) {}

  get username(): string {
    return this.auth.getUsername() || 'Nhân viên';
  }

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.orderService.search({ channel: 'ONLINE' }).subscribe({
      next: orders => {
        this.orders.set(orders);
        this.loading.set(false);
      },
      error: err => {
        this.error.set(err?.error?.message || 'Không thể tải tổng quan đơn hàng.');
        this.loading.set(false);
      }
    });
  }
}
