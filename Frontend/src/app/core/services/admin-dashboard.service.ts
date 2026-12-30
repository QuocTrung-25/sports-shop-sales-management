import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';

export interface PendingOrder {
  id: number;
  orderCode: string;
  customerName: string;
  totalAmount: number;
  status: string;
}

export interface AdminDashboardSummary {
  totalRevenue: number;
  completedOrders: number;
  totalImportCost: number;
  estimatedProfit: number;
  adminSales: number;
  sellerCommission: number;
  pendingOrders: PendingOrder[];
}

@Injectable({ providedIn: 'root' })
export class AdminDashboardService {
  constructor(private readonly http: HttpClient) {}

  getSummary(): Observable<AdminDashboardSummary> {
    return this.http.get<AdminDashboardSummary>(`${environment.apiUrl}/admin/dashboard/summary`);
  }

  getPendingOrders(): Observable<PendingOrder[]> {
    return this.http.get<PendingOrder[]>(`${environment.apiUrl}/admin/dashboard/pending-orders`);
  }
}
