import { Component, OnInit, computed, signal } from '@angular/core';
import { CurrencyPipe } from '@angular/common';
import { RouterLink } from '@angular/router';

import { AdminDashboardService, AdminDashboardSummary } from '../../core/services/admin-dashboard.service';
import { AuthService } from '../../core/services/auth.service';
import { AdminUserService, ReportPeriod, RevenueReport } from '../../core/services/admin-user.service';
import { InventoryService, LowStockItem } from '../../core/services/inventory.service';

@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [CurrencyPipe, RouterLink],
  templateUrl: './dashboard.component.html'
})
export class DashboardComponent implements OnInit {
  readonly summary = signal<AdminDashboardSummary | null>(null);
  readonly report = signal<RevenueReport | null>(null);
  readonly lowStock = signal<LowStockItem[] | null>(null);
  readonly chartPeriod = signal<ReportPeriod>('MONTH');
  readonly summaryLoading = signal(true);
  readonly reportLoading = signal(true);
  readonly lowStockLoading = signal(true);
  readonly summaryError = signal('');
  readonly reportError = signal('');
  readonly lowStockError = signal('');

  readonly lowStockTop = computed(() => (this.lowStock() ?? [])
    .slice()
    .sort((left, right) => left.quantity - right.quantity)
    .slice(0, 5));
  readonly chartHasData = computed(() => this.chartBars().some(bar =>
    bar.revenue !== 0 || bar.purchaseCost !== 0 || bar.profit !== 0));

  readonly chartBars = computed(() => {
    const report = this.report();
    const points = report?.chart ?? [];
    if (!report || !points.length) return [];

    const bars = points.map(point => ({
      label: point.label,
      revenue: report.breakdown
        .filter(day => day.date >= point.from && day.date <= point.to)
        .reduce((total, day) => total + day.revenue, 0),
      purchaseCost: Number(point.purchaseCost) || 0,
      profit: Number(point.profit) || 0
    }));
    const maximum = Math.max(1, ...bars.flatMap(point => [
      Math.abs(point.revenue),
      Math.abs(point.purchaseCost),
      Math.abs(point.profit)
    ]));
    const groupWidth = 900 / bars.length;
    const barWidth = Math.min(18, groupWidth * 0.2);
    const baseline = 220;
    const positiveHeight = 170;
    const labelStep = Math.max(1, Math.ceil(bars.length / 14));

    return bars.map((point, index) => {
      const center = groupWidth * (index + 0.5);
      const revenueHeight = point.revenue === 0 ? 0 : Math.max(4, Math.abs(point.revenue) / maximum * positiveHeight);
      const purchaseHeight = point.purchaseCost === 0 ? 0 : Math.max(4, Math.abs(point.purchaseCost) / maximum * positiveHeight);
      const profitHeight = point.profit === 0 ? 0 : Math.max(4, Math.abs(point.profit) / maximum * positiveHeight);
      return {
        ...point,
        revenueX: center - barWidth * 1.5 - 2,
        revenueY: baseline - revenueHeight,
        revenueHeight,
        revenueFill: point.revenue < 0 ? '#EF4444' : '#22C55E',
        purchaseX: center - barWidth / 2,
        purchaseY: baseline - purchaseHeight,
        purchaseHeight,
        purchaseFill: point.purchaseCost < 0 ? '#EF4444' : '#F97316',
        profitX: center + barWidth / 2 + 2,
        profitY: baseline - profitHeight,
        profitHeight,
        profitFill: '#EF4444',
        barWidth,
        labelX: center,
        showLabel: bars.length <= 14 || index % labelStep === 0
      };
    });
  });

  constructor(
    private readonly auth: AuthService,
    private readonly adminService: AdminUserService,
    private readonly inventoryService: InventoryService,
    private readonly dashboardService: AdminDashboardService
  ) {}

  ngOnInit(): void {
    this.loadSummary();
    this.loadLowStock();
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

  loadLowStock(): void {
    this.lowStockLoading.set(true);
    this.lowStockError.set('');
    this.inventoryService.getLowStock().subscribe({
      next: (items) => {
        this.lowStock.set(items);
        this.lowStockLoading.set(false);
      },
      error: (err) => {
        this.lowStockError.set(err?.error?.message || 'Không thể tải cảnh báo tồn kho.');
        this.lowStockLoading.set(false);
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

  stockLevelLabel(item: LowStockItem): string {
    return item.quantity <= 2 ? 'Rất thấp' : 'Sắp hết';
  }

  stockLevelIsCritical(item: LowStockItem): boolean {
    return item.quantity <= 2;
  }

  vnd(value: number): string {
    return `${new Intl.NumberFormat('vi-VN').format(value)} ₫`;
  }

  get username(): string {
    return this.auth.getUsername() || 'Admin';
  }
}
