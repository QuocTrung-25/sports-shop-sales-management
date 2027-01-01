import { CurrencyPipe, DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { CustomerOrder } from '../../../core/models/order.model';
import { SupportOrder } from '../../../core/models/order-support.model';
import { AuthService } from '../../../core/services/auth.service';
import { OrderService } from '../../../core/services/order.service';
import { OrderSupportComponent } from '../../../shared/components/order-support/order-support.component';

@Component({
  selector: 'app-buyer-contacts',
  standalone: true,
  imports: [CurrencyPipe, DatePipe, FormsModule, OrderSupportComponent, RouterLink],
  templateUrl: './buyer-contacts.component.html'
})
export class BuyerContactsComponent implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly ordersApi = inject(OrderService);
  private readonly router = inject(Router);

  readonly orders = signal<CustomerOrder[]>([]);
  readonly loading = signal(false);
  readonly error = signal('');
  readonly supportOrder = signal<SupportOrder | null>(null);
  readonly filteredOrders = computed(() => {
    const query = this.query.trim().toLocaleLowerCase();
    return this.orders().filter(order =>
      (!this.status || order.status === this.status)
      && (!query || order.orderCode.toLocaleLowerCase().includes(query)
        || order.items?.some(item => item.productName.toLocaleLowerCase().includes(query)))
    );
  });

  query = '';
  status: CustomerOrder['status'] | '' = '';

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    const buyer = this.auth.session();
    if (!buyer || this.loading()) return;

    this.loading.set(true);
    this.error.set('');
    this.ordersApi.getMyOrders().pipe(finalize(() => this.loading.set(false))).subscribe({
      next: orders => {
        if (this.auth.session() === buyer) this.orders.set(orders);
      },
      error: (error: HttpErrorResponse) => {
        if (this.auth.session() !== buyer) return;
        if (error.status === 401) {
          this.auth.clearSession();
          void this.router.navigate(['/login'], { queryParams: { returnTo: '/contact' } });
          return;
        }
        this.error.set('Không thể tải đơn hàng của bạn. Vui lòng thử lại.');
      }
    });
  }

  statusLabel(status: CustomerOrder['status']): string {
    return ({
      PENDING: 'Chờ xác nhận',
      CONFIRMED: 'Đã xác nhận',
      COMPLETED: 'Hoàn tất',
      CANCELLED: 'Đã hủy'
    })[status];
  }
}
