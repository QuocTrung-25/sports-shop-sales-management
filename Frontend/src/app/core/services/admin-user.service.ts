import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { CreateUserRequest, UserSummary } from '../models/user.model';

export type ReportPeriod = 'WEEK' | 'MONTH' | 'YEAR' | 'CUSTOM';

export interface RevenueReport {
  period: ReportPeriod;
  from: string;
  to: string;
  totalRevenue: number;
  orderCount: number;
  avgOrderValue: number;
  revenueByChannel: { online: number; pos: number };
  purchaseCost: number;
  adminSales: number;
  sellerCommission: number;
  profit: number;
  chart: {
    label: string;
    from: string;
    to: string;
    purchaseCost: number;
    adminSales: number;
    sellerCommission: number;
    profit: number;
  }[];
  breakdown: {
    date: string;
    revenue: number;
    onlineRevenue: number;
    posRevenue: number;
    orders: number;
    adminSales: number;
    sellerCommission: number;
  }[];
  topProducts: {
    variantId: number;
    productName: string;
    quantitySold: number;
    revenue: number;
  }[];
}

@Injectable({ providedIn: 'root' })
export class AdminUserService {
  constructor(private readonly http: HttpClient) {}

  getUsers(): Observable<UserSummary[]> {
    return this.http.get<UserSummary[]>(`${environment.apiUrl}/admin/users`);
  }

  createUser(request: CreateUserRequest): Observable<UserSummary> {
    return this.http.post<UserSummary>(`${environment.apiUrl}/admin/users`, request);
  }

  updateUserStatus(id: number, enabled: boolean): Observable<UserSummary> {
    return this.http.patch<UserSummary>(`${environment.apiUrl}/admin/users/${id}/status`, { enabled });
  }

  getRevenueReport(period: ReportPeriod = 'MONTH', from?: string, to?: string): Observable<RevenueReport> {
    const params: Record<string, string> = { period };
    if (from) params['from'] = from;
    if (to) params['to'] = to;
    return this.http.get<RevenueReport>(`${environment.apiUrl}/admin/reports/revenue`, { params });
  }
}
