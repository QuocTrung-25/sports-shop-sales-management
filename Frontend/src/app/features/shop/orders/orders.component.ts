import { CurrencyPipe, DatePipe, NgTemplateOutlet } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, ElementRef, OnInit, ViewChild, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { finalize, Subscription } from 'rxjs';
import { CustomerOrder, CustomerOrderDetail } from '../../../core/models/order.model';
import { AuthService } from '../../../core/services/auth.service';
import { OrderService } from '../../../core/services/order.service';
import { OrderPaymentService, SepayQrMethod } from '../../../core/services/order-payment.service';
import { ListPaginationComponent } from '../../../shared/components/list-pagination/list-pagination.component';
import { paginateList } from '../../../shared/components/list-pagination/list-pagination';
import { NavbarComponent } from '../../../shared/components/navbar/navbar.component';
import { OrderReviewComponent } from './order-review/order-review.component';
import { SupportOrder } from '../../../core/models/order-support.model';
import { OrderSupportComponent } from '../../../shared/components/order-support/order-support.component';

const ORDERS_PAGE_SIZE = 5;

@Component({
  selector: 'app-orders',
  standalone: true,
  imports: [OrderSupportComponent, OrderReviewComponent, CurrencyPipe, DatePipe, NgTemplateOutlet, RouterLink, NavbarComponent, ListPaginationComponent],
  templateUrl: './orders.component.html',
  styleUrl: '../../../shared/styles/success-dialog.scss',
  styles: [`
    dialog::backdrop { background: rgb(0 0 0 / 40%); }

    .order-product-thumbnail {
      display: grid;
      place-items: center;
      flex: 0 0 3rem;
      width: 3rem;
      height: 3rem;
    }

    .order-product-thumbnail img {
      width: 100%;
      height: 100%;
      object-fit: contain;
    }
  `]
})
export class OrdersComponent implements OnInit {
  @ViewChild('cancelDialog') private cancelDialog?: ElementRef<HTMLDialogElement>;
  @ViewChild('sepayDialog') private sepayDialog?: ElementRef<HTMLDialogElement>;
  @ViewChild('paymentSuccessDialog') private paymentSuccessDialog?: ElementRef<HTMLDialogElement>;
  private readonly payments = inject(OrderPaymentService);
  private readonly paymentQuery = inject(ActivatedRoute).snapshot.queryParamMap;
  private requestedPaymentId = this.paymentQuery.get('sepayOrder') ?? this.paymentQuery.get('pay');
  private readonly ordersApi = inject(OrderService);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  private detailRequest?: Subscription;
  private requestedSupportId = inject(ActivatedRoute).snapshot.queryParamMap.get('support');

  readonly orders = signal<CustomerOrder[]>([]);
  readonly pagination = paginateList(this.orders, ORDERS_PAGE_SIZE);
  readonly supportOrder = signal<SupportOrder | null>(null);
  readonly paymentBusy = signal<CustomerOrder['id'] | null>(null);
  readonly sepayTarget = signal<CustomerOrder | null>(null);
  readonly loading = signal(false);
  readonly error = signal('');
  readonly expandedId = signal<CustomerOrder['id'] | null>(null);
  readonly detail = signal<CustomerOrderDetail | null>(null);
  readonly detailError = signal('');
  readonly cancelTarget = signal<CustomerOrder | null>(null);
  readonly cancelling = signal(false);
  readonly cancelError = signal('');
  readonly failedImages = signal(new Set<string>());
  readonly notice = signal<{ success: boolean; message: string } | null>(null);

  readonly statuses: Record<CustomerOrder['status'], { label: string; badge: string }> = {
    PENDING: { label: 'Chờ xác nhận', badge: 'text-bg-warning' },
    CONFIRMED: { label: 'Đã xác nhận', badge: 'text-bg-primary' },
    COMPLETED: { label: 'Đã hoàn tất', badge: 'text-bg-success' },
    CANCELLED: { label: 'Đã hủy', badge: 'text-bg-secondary' }
  };

  ngOnInit(): void {
    this.loadOrders();
  }

  loadOrders(): void {
    const buyer = this.auth.session();
    if (!buyer || this.loading()) return;

    this.detailRequest?.unsubscribe();
    this.expandedId.set(null);
    this.detail.set(null);
    this.error.set('');
    this.loading.set(true);
    this.ordersApi.getMyOrders().pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.loading.set(false))
    ).subscribe({
      next: orders => {
        if (this.auth.session() !== buyer) return;
        this.pagination.reset();
        this.orders.set(orders);
        if (this.requestedPaymentId) {
          const order = orders.find(item => String(item.id) === this.requestedPaymentId);
          this.requestedPaymentId = null;
          if (order?.paymentMethod === 'TRANSFER' && order.status !== 'CANCELLED') {
            this.pagination.goToPage(Math.floor(orders.indexOf(order) / ORDERS_PAGE_SIZE) + 1);
            if (this.paymentQuery.has('sepayOrder') || order.paymentStatus === 'PAID') {
              this.payOnline(order, 'check', this.paymentQuery.get('sepayResult'));
            } else {
              this.chooseSepayMethod(order);
            }
          }
        }
        if (this.requestedSupportId) {
          const order = orders.find(item => String(item.id) === this.requestedSupportId);
          if (order) this.pagination.goToPage(Math.floor(orders.indexOf(order) / ORDERS_PAGE_SIZE) + 1);
          this.supportOrder.set(order ?? null);
          this.requestedSupportId = null;
        }
      },
      error: (error: HttpErrorResponse) => {
        if (this.auth.session() !== buyer || this.redirectIfExpired(error)) return;
        this.error.set('Không thể tải đơn hàng. Vui lòng thử lại.');
      }
    });
  }

  goToPage(page: number, heading: HTMLElement): void {
    if (!this.pagination.goToPage(page)) return;
    if (!this.pagination.visibleItems().some(order => order.id === this.expandedId())) {
      this.detailRequest?.unsubscribe();
      this.expandedId.set(null);
      this.detail.set(null);
    }
    heading.focus({ preventScroll: true });
    heading.scrollIntoView({ block: 'start' });
  }

  chooseSepayMethod(order: CustomerOrder): void {
    if (this.paymentBusy() !== null) return;
    this.notice.set(null);
    this.sepayTarget.set(order);
    this.sepayDialog?.nativeElement.showModal();
  }

  startSepay(method: SepayQrMethod): void {
    const order = this.sepayTarget();
    if (!order) return;
    this.sepayDialog?.nativeElement.close();
    this.payOnline(order, method);
  }

  payOnline(order: CustomerOrder, action: 'check' | SepayQrMethod, returnResult: string | null = null): void {
    const buyer = this.auth.session();
    if (!buyer || this.paymentBusy() !== null) return;

    this.notice.set(null);
    this.paymentBusy.set(order.id);
    this.payments.sepay(order.id, action).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.paymentBusy.set(null))
    ).subscribe({
      next: payment => {
        if (this.auth.session() !== buyer) return;
        if (payment.paymentStatus === 'PAID') {
          this.orders.update(orders => orders.map(item => item.id === order.id ? { ...item, paymentStatus: 'PAID' } : item));
          if (this.detail()?.id === order.id) {
            this.detail.update(detail => detail ? { ...detail, paymentStatus: 'PAID' } : null);
          }
          this.paymentSuccessDialog?.nativeElement.showModal();
        } else if (action !== 'check' && payment.checkout) {
          this.payments.openCheckout(payment.checkout);
        } else if (returnResult === 'cancel' || returnResult === 'error') {
          this.notice.set({ success: false, message: 'Phiên thanh toán chưa hoàn tất. Bạn có thể thử lại từ đơn hàng này.' });
        } else {
          this.notice.set({ success: false, message: 'Cổng thanh toán chưa xác nhận giao dịch. Bạn có thể kiểm tra lại hoặc tiếp tục thanh toán.' });
        }
      },
      error: (error: HttpErrorResponse) => {
        if (this.auth.session() !== buyer || this.redirectIfExpired(error)) return;
        this.notice.set({ success: false, message: error.error?.detail || 'Không thể kết nối cổng thanh toán. Vui lòng thử lại.' });
      }
    });
  }

  toggleDetail(order: CustomerOrder): void {
    this.detailRequest?.unsubscribe();
    if (this.expandedId() === order.id) {
      this.expandedId.set(null);
      this.detail.set(null);
      return;
    }
    this.expandedId.set(order.id);
    this.loadDetail(order);
  }

  loadDetail(order: CustomerOrder): void {
    const buyer = this.auth.session();
    if (!buyer) return;

    this.detailRequest?.unsubscribe();
    this.detail.set(null);
    this.detailError.set('');
    this.detailRequest = this.ordersApi.getMyOrder(order.id).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: detail => {
        if (this.auth.session() !== buyer) return;
        this.detail.set(detail);
        this.orders.update(orders => orders.map(current =>
          current.id === detail.id ? { ...current, status: detail.status, paymentStatus: detail.paymentStatus } : current));
      },
      error: (error: HttpErrorResponse) => {
        if (this.auth.session() !== buyer || this.redirectIfExpired(error)) return;
        this.detailError.set(error.status === 404 ? 'Không tìm thấy đơn hàng.' : 'Không thể tải chi tiết đơn hàng.');
      }
    });
  }

  requestCancel(order: CustomerOrder): void {
    if (order.status !== 'PENDING' || this.cancelling()) return;
    this.cancelError.set('');
    this.notice.set(null);
    this.cancelTarget.set(order);
    this.cancelDialog?.nativeElement.showModal();
  }

  confirmCancel(): void {
    const buyer = this.auth.session();
    const order = this.cancelTarget();
    if (!buyer || !order || this.cancelling()) return;

    this.cancelError.set('');
    this.cancelling.set(true);
    this.ordersApi.cancelMyOrder(order.id).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.cancelling.set(false))
    ).subscribe({
      next: updated => {
        if (this.auth.session() !== buyer) return;
        this.orders.update(orders => orders.map(current => current.id === updated.id ? { ...current, ...updated } : current));
        if (this.expandedId() === updated.id) {
          this.detailRequest?.unsubscribe();
          this.detail.update(detail => detail ? { ...detail, status: updated.status } : null);
          if (!this.detail()) this.loadDetail(updated);
        }
        this.notice.set({ success: true, message: `Đã hủy đơn ${updated.orderCode}.` });
        this.cancelDialog?.nativeElement.close();
      },
      error: (error: HttpErrorResponse) => {
        if (this.auth.session() !== buyer || this.redirectIfExpired(error)) return;
        if (error.status === 409 || error.status === 404) {
          this.cancelDialog?.nativeElement.close();
          this.notice.set({
            success: false,
            message: error.status === 409 ? (error.error?.detail || 'Đơn hàng không còn chờ xác nhận.') : 'Không tìm thấy đơn hàng.'
          });
          this.loadOrders();
        } else {
          this.cancelError.set('Không thể hủy đơn hàng. Vui lòng thử lại.');
        }
      }
    });
  }

  markImageUnavailable(url: string): void {
    this.failedImages.update(failed => new Set([...failed, url]));
  }

  private redirectIfExpired(error: HttpErrorResponse): boolean {
    if (error.status !== 401) return false;
    this.auth.clearSession();
    void this.router.navigate(['/login'], { queryParams: { returnTo: '/account/orders' } });
    return true;
  }
}
