import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { SellerDashboard } from '../models/seller-dashboard.model';
import { environment } from '../../../environments/environment';

@Injectable({ providedIn: 'root' })
export class SellerDashboardService {
  constructor(private readonly http: HttpClient) {}

  getSellerDashboard(): Observable<SellerDashboard> {
    return this.http.get<SellerDashboard>(`${environment.apiUrl}/seller/dashboard`);
  }
}
