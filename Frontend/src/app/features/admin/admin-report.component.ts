import { Component, OnInit, computed, signal } from '@angular/core';
import { CurrencyPipe } from '@angular/common';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { Router } from '@angular/router';

import { AdminUserService, ReportPeriod, RevenueReport } from '../../core/services/admin-user.service';
import { NotificationService } from '../../core/services/notification.service';

@Component({
  selector: 'app-admin-report',
  standalone: true,
  imports: [CurrencyPipe, ReactiveFormsModule],
  templateUrl: './admin-report.component.html'
})
export class AdminReportComponent implements OnInit {
  readonly revenue = signal<RevenueReport | null>(null);
  readonly error = signal('');
  readonly loading = signal(false);
  readonly period = signal<ReportPeriod>('MONTH');
  readonly todaySelected = signal(false);
  readonly showCustomDateInputs = computed(() => this.period() === 'CUSTOM' && !this.todaySelected());

  readonly reportFilter = new FormGroup({
    from: new FormControl('', { nonNullable: true }),
    to: new FormControl('', { nonNullable: true })
  });

  readonly chartBars = computed(() => {
    const report = this.revenue();
    const points = report?.chart ?? [];
    if (!points.length) return [];
    const breakdown = report?.breakdown ?? [];

    const values = points.map(point => ({
      revenue: breakdown
        .filter(day => day.date >= point.from && day.date <= point.to)
        .reduce((total, day) => total + day.revenue, 0),
      purchaseCost: Number(point.purchaseCost) || 0,
      profit: Number(point.profit) || 0
    }));
    const maximum = Math.max(1, ...values.flatMap(point => [
      Math.abs(point.revenue),
      Math.abs(point.purchaseCost),
      Math.abs(point.profit)
    ]));
    const groupWidth = 900 / points.length;
    const barWidth = Math.min(18, groupWidth * 0.2);
    const baseline = 238;
    const positiveHeight = 190;
    const labelStep = Math.max(1, Math.ceil(points.length / 14));

    return points.map((point, index) => {
      const center = groupWidth * (index + 0.5);
      const { revenue, purchaseCost, profit } = values[index];
      const revenueHeight = revenue === 0 ? 0 : Math.max(4, Math.abs(revenue) / maximum * positiveHeight);
      const purchaseHeight = purchaseCost === 0 ? 0 : Math.max(4, Math.abs(purchaseCost) / maximum * positiveHeight);
      const profitHeight = profit === 0 ? 0 : Math.max(4, Math.abs(profit) / maximum * positiveHeight);
      return {
        ...point,
        revenue,
        purchaseCost,
        profit,
        revenueX: center - barWidth * 1.5 - 2,
        revenueY: baseline - revenueHeight,
        revenueHeight,
        revenueFill: revenue < 0 ? '#EF4444' : '#22C55E',
        purchaseX: center - barWidth / 2,
        purchaseY: baseline - purchaseHeight,
        purchaseHeight,
        purchaseFill: purchaseCost < 0 ? '#EF4444' : '#F97316',
        profitX: center + barWidth / 2 + 2,
        profitY: baseline - profitHeight,
        profitHeight,
        profitFill: '#EF4444',
        barWidth,
        showLabel: points.length <= 14 || index % labelStep === 0,
        labelX: center
      };
    });
  });

  constructor(
    private readonly adminService: AdminUserService,
    private readonly notifications: NotificationService,
    private readonly router: Router
  ) {}

  ngOnInit(): void {
    this.loadRevenue();
  }

  selectPeriod(period: ReportPeriod): void {
    this.period.set(period);
    this.todaySelected.set(false);
    this.error.set('');
    if (period !== 'CUSTOM') this.loadRevenue();
  }

  selectToday(): void {
    const now = new Date();
    const today = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`;
    this.period.set('CUSTOM');
    this.todaySelected.set(true);
    this.reportFilter.setValue({ from: today, to: today });
    this.error.set('');
    this.loadRevenue();
  }

  loadRevenue(): void {
    this.error.set('');
    const period = this.period();
    const { from, to } = this.reportFilter.getRawValue();
    if (period === 'CUSTOM') {
      if (!from || !to) {
        this.setError('Vui lòng chọn đầy đủ ngày bắt đầu và ngày kết thúc.');
        return;
      }
      if (from > to) {
        this.setError('Ngày bắt đầu không được sau ngày kết thúc.');
        return;
      }
    }

    this.loading.set(true);
    this.adminService.getRevenueReport(
      period,
      period === 'CUSTOM' ? from : undefined,
      period === 'CUSTOM' ? to : undefined
    ).subscribe({
      next: (report) => {
        this.revenue.set(report);
        this.loading.set(false);
      },
      error: (err) => {
        this.setError(err?.error?.message || 'Không thể tải báo cáo doanh thu.');
        this.loading.set(false);
      }
    });
  }

  viewAllProducts(): void {
    const report = this.revenue();
    if (!report || this.loading() || report.period !== this.period()) return;

    const queryParams: Record<string, string> = {
      sort: 'best_selling',
      period: report.period
    };
    if (report.period === 'CUSTOM') {
      queryParams['from'] = report.from;
      queryParams['to'] = report.to;
    }
    this.router.navigate(['/admin/products'], { queryParams });
  }

  vnd(value: number): string {
    return `${new Intl.NumberFormat('vi-VN').format(value)} ₫`;
  }

  private setError(message: string): void {
    this.error.set(message);
    this.notifications.show(message, 'danger');
  }
}
