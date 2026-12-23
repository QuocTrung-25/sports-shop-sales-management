import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { CreateUserRequest, UserSummary } from '../models/user.model';

export interface RevenueReport {
  totalRevenue: number;
  orderCount: number;
  breakdown: { date: string; revenue: number; orders: number }[];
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

  getRevenueReport(from?: string, to?: string): Observable<RevenueReport> {
    const params: Record<string, string> = {};
    if (from) params['from'] = from;
    if (to) params['to'] = to;
    return this.http.get<RevenueReport>(`${environment.apiUrl}/admin/reports/revenue`, { params });
  }
}
