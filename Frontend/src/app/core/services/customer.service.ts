import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { Customer } from '../models/customer.model';
import { Order } from '../models/order.model';
import { PageResponse } from '../models/page.model';

@Injectable({ providedIn: 'root' })
export class CustomerService {
  constructor(private readonly http: HttpClient) {}
  search(query = ''): Observable<Customer[]> {
    return this.http.get<Customer[]>(`${environment.apiUrl}/customers`, { params: { q: query } });
  }
  searchSeller(query = '', page = 0, size = 10, sortBy = 'fullName', direction: 'asc' | 'desc' = 'asc'): Observable<PageResponse<Customer>> {
    return this.http.get<PageResponse<Customer>>(`${environment.apiUrl}/seller/customers`, {
      params: { q: query, page, size, sortBy, direction }
    });
  }
  create(customer: Customer): Observable<Customer> {
    return this.http.post<Customer>(`${environment.apiUrl}/customers`, customer);
  }

  getOrders(customerId: number): Observable<Order[]> {
    return this.http.get<Order[]>(`${environment.apiUrl}/customers/${customerId}/orders`);
  }

  getSellerOrders(customerId: number, page = 0, size = 10): Observable<PageResponse<Order>> {
    return this.http.get<PageResponse<Order>>(`${environment.apiUrl}/seller/customers/${customerId}/orders`, {
      params: { page, size, sortBy: 'createdAt', direction: 'desc' }
    });
  }
}
