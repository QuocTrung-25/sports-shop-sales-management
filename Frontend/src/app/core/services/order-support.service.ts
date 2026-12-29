import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { OrderConversation, OrderMessage, OrderSupportHistory, SupportOrder } from '../models/order-support.model';

@Injectable({ providedIn: 'root' })
export class OrderSupportService {
  private readonly url = `${environment.apiUrl}`;

  constructor(private readonly http: HttpClient) {}

  inbox(): Observable<OrderConversation[]> {
    return this.http.get<OrderConversation[]>(`${this.url}/seller/order-support`);
  }

  history(id: SupportOrder['id'], staff: boolean): Observable<OrderSupportHistory> {
    return this.http.get<OrderSupportHistory>(this.path(id, staff));
  }

  send(id: SupportOrder['id'], staff: boolean, content: string): Observable<OrderMessage> {
    return this.http.post<OrderMessage>(this.path(id, staff), { content });
  }

  private path(id: SupportOrder['id'], staff: boolean): string {
    return (staff ? '/seller/order-support/' : '/orders/') + encodeURIComponent(id) + '/messages';
  }

}
