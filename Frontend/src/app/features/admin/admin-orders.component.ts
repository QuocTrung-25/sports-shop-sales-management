import { Component, OnInit, signal } from '@angular/core';
import { CurrencyPipe } from '@angular/common';
import { RouterLink } from '@angular/router';

import { AdminDashboardService, PendingOrder } from '../../core/services/admin-dashboard.service';

@Component({
  selector: 'app-admin-orders',
  standalone: true,
  imports: [CurrencyPipe, RouterLink],
  templateUrl: './admin-orders.component.html'
})
export class AdminOrdersComponent implements OnInit {
  readonly orders = signal<PendingOrder[]>([]);
  readonly loading = signal(true);
  readonly error = signal('');

  constructor(private readonly dashboardService: AdminDashboardService) {}

  ngOnInit(): void {
    this.dashboardService.getPendingOrders().subscribe({
      next: orders => {
        this.orders.set(orders);
        this.loading.set(false);
      },
      error: err => {
        this.error.set(err?.error?.message || 'Không thể tải danh sách đơn hàng.');
        this.loading.set(false);
      }
    });
  }
}
