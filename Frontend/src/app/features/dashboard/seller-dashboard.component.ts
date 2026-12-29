import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, OnInit, computed, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { SellerDashboard } from '../../core/models/seller-dashboard.model';
import { AuthService } from '../../core/services/auth.service';
import { SellerDashboardService } from '../../core/services/seller-dashboard.service';

@Component({
  selector: 'app-seller-dashboard',
  standalone: true,
  imports: [CurrencyPipe, DatePipe, RouterLink],
  templateUrl: './seller-dashboard.component.html'
})
export class SellerDashboardComponent implements OnInit {
  readonly dashboard = signal<SellerDashboard | null>(null);
  readonly loading = signal(true);
  readonly error = signal('');
  readonly maxDailyRevenue = computed(() => Math.max(
    0,
    ...(this.dashboard()?.revenueTrend.map(day => day.posRevenue + day.onlineRevenue) ?? [])
  ));

  constructor(private readonly dashboardService: SellerDashboardService, private readonly auth: AuthService) {}

  get username(): string {
    return this.auth.getUsername() || 'Nhân viên';
  }

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.error.set('');
    this.dashboardService.getSellerDashboard().subscribe({
      next: summary => {
        this.dashboard.set(summary);
        this.loading.set(false);
      },
      error: err => {
        this.error.set(err?.error?.detail || err?.error?.message || 'Không thể tải tổng quan Seller.');
        this.loading.set(false);
      }
    });
  }

  channelBarHeight(revenue: number): number {
    return this.maxDailyRevenue() > 0 ? Math.max(revenue > 0 ? 3 : 0, revenue / this.maxDailyRevenue() * 100) : 0;
  }
}
