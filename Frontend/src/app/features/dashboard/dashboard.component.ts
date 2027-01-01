import { Component, OnInit, computed, signal } from '@angular/core';
import { CurrencyPipe } from '@angular/common';
import { RouterLink } from '@angular/router';

import { AdminDashboardService, AdminDashboardSummary } from '../../core/services/admin-dashboard.service';
import { AuthService } from '../../core/services/auth.service';
import { AdminUserService, ReportPeriod, RevenueReport } from '../../core/services/admin-user.service';

@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [CurrencyPipe, RouterLink],
  templateUrl: './dashboard.component.html'
})
export class DashboardComponent implements OnInit {
  readonly summary = signal<AdminDashboardSummary | null>(null);
  readonly report = signal<RevenueReport | null>(null);
  readonly chartPeriod = signal<ReportPeriod>('MONTH');
  readonly summaryLoading = signal(true);
  readonly reportLoading = signal(true);
  readonly summaryError = signal('');
  readonly reportError = signal('');
  readonly chartHasData = computed(() => this.chartBars().some(bar =>
    bar.adminSales !== 0 || bar.purchaseCost !== 0 || bar.sellerCommission !== 0));

  readonly chartBars = computed(() => {
    const report = this.report();
    const points = report?.chart ?? [];
    if (!report || !points.length) return [];

    const bars = points.map(point => ({
      label: point.label,
      adminSales: Number(point.adminSales) || 0,
      sellerCommission: Number(point.sellerCommission) || 0,
      purchaseCost: Number(point.purchaseCost) || 0,
    }));
    const maximum = Math.max(1, ...bars.flatMap(point => [
      Math.abs(point.adminSales),
      Math.abs(point.sellerCommission),
      Math.abs(point.purchaseCost),
    ]));
    const groupWidth = 900 / bars.length;
    const barWidth = Math.min(18, groupWidth * 0.2);
    const baseline = 220;
    const positiveHeight = 170;
    const labelStep = Math.max(1, Math.ceil(bars.length / 14));

    return bars.map((point, index) => {
      const center = groupWidth * (index + 0.5);
      const adminSalesHeight = point.adminSales === 0 ? 0 : Math.max(4, point.adminSales / maximum * positiveHeight);
      const commissionHeight = point.sellerCommission === 0 ? 0 : Math.max(4, point.sellerCommission / maximum * positiveHeight);
      const purchaseHeight = point.purchaseCost === 0 ? 0 : Math.max(4, Math.abs(point.purchaseCost) / maximum * positiveHeight);
      return {
        ...point,
        purchaseX: center - barWidth * 1.5 - 2,
        purchaseY: baseline - purchaseHeight,
        purchaseHeight,
        purchaseFill: '#F97316',
        adminSalesX: center - barWidth / 2,
        adminSalesY: baseline - adminSalesHeight,
        adminSalesHeight,
        adminSalesFill: '#2563EB',
        commissionX: center + barWidth / 2 + 2,
        commissionY: baseline - commissionHeight,
        commissionHeight,
        commissionFill: '#22C55E',
        barWidth,
        labelX: center,
        showLabel: bars.length <= 14 || index % labelStep === 0
      };
    });
  });

  constructor(
    private readonly auth: AuthService,
    private readonly adminService: AdminUserService,
    private readonly dashboardService: AdminDashboardService
  ) {}

  ngOnInit(): void {
    this.loadSummary();
    this.loadReport();
  }

  loadSummary(): void {
    this.summaryLoading.set(true);
    this.summaryError.set('');
    this.dashboardService.getSummary().subscribe({
      next: (summary) => {
        this.summary.set(summary);
        this.summaryLoading.set(false);
      },
      error: (err) => {
        this.summaryError.set(err?.error?.message || 'Không thể tải thống kê cửa hàng.');
        this.summaryLoading.set(false);
      }
    });
  }

  selectChartPeriod(period: ReportPeriod): void {
    this.chartPeriod.set(period);
    this.loadReport();
  }

  loadReport(): void {
    this.reportLoading.set(true);
    this.reportError.set('');
    this.adminService.getRevenueReport(this.chartPeriod()).subscribe({
      next: (report) => {
        this.report.set(report);
        this.reportLoading.set(false);
      },
      error: (err) => {
        this.reportError.set(err?.error?.message || 'Không thể tải biểu đồ doanh thu.');
        this.reportLoading.set(false);
      }
    });
  }

  periodLabel(): string {
    switch (this.chartPeriod()) {
      case 'WEEK': return 'Tuần này';
      case 'MONTH': return 'Tháng này';
      case 'YEAR': return 'Năm nay';
      default: return '';
    }
  }

  vnd(value: number): string {
    return `${new Intl.NumberFormat('vi-VN').format(value)} ₫`;
  }

  get username(): string {
    return this.auth.getUsername() || 'Admin';
  }
}
