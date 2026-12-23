import { Component, OnInit, signal } from '@angular/core';
import { CurrencyPipe } from '@angular/common';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';

import { AdminUserService, RevenueReport } from '../../core/services/admin-user.service';

@Component({
  selector: 'app-admin-report',
  standalone: true,
  imports: [CurrencyPipe, ReactiveFormsModule],
  templateUrl: './admin-report.component.html'
})
export class AdminReportComponent implements OnInit {
  readonly revenue = signal<RevenueReport | null>(null);
  readonly error = signal('');

  readonly reportFilter = new FormGroup({
    from: new FormControl('', { nonNullable: true }),
    to: new FormControl('', { nonNullable: true })
  });

  constructor(private readonly adminService: AdminUserService) {}

  ngOnInit(): void {
    this.loadRevenue();
  }

  loadRevenue(): void {
    this.error.set('');
    const { from, to } = this.reportFilter.getRawValue();
    this.adminService.getRevenueReport(from || undefined, to || undefined).subscribe({
      next: (report) => this.revenue.set(report),
      error: (err) => this.error.set(err?.error?.message || 'Không thể tải báo cáo doanh thu.')
    });
  }
}
