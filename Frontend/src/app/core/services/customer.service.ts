import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { Customer } from '../models/customer.model';
import { AuthService } from './auth.service';

@Injectable({ providedIn: 'root' })
export class CustomerService {
  constructor(private readonly http: HttpClient, private readonly auth: AuthService) {}
  search(query = ''): Observable<Customer[]> {
    return this.http.get<Customer[]>(`${environment.apiUrl}/customers`, { params: { q: query }, withCredentials: true });
  }
  create(customer: Customer): Observable<Customer> {
    return this.auth.postWithSession<Customer>('/customers', customer);
  }
}
