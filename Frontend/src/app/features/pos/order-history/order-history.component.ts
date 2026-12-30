import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { Observable, map } from 'rxjs';
import { Order, OrderStatus } from '../../../core/models/order.model';
import { OrderPaymentService, SellerPaymentResult } from '../../../core/services/order-payment.service';
import { OrderService } from '../../../core/services/order.service';
import { SellerPaginationComponent } from '../../seller/seller-pagination.component';

@Component({
  selector: 'app-order-history',
  standalone: true,
  imports: [CurrencyPipe, DatePipe, FormsModule, RouterLink, SellerPaginationComponent],
  templateUrl: './order-history.component.html',
  styleUrl: './order-history.component.scss'
})
export class OrderHistoryComponent implements OnInit {
  readonly orders = signal<Order[]>([]);
  readonly selectedOrder = signal<Order | null>(null);
  readonly loading = signal(false);
  readonly actioningId = signal<number | null>(null);
  readonly error = signal('');
  readonly notice = signal('');
  readonly page = signal(0);
  readonly pageSize = signal(10);
  readonly totalElements = signal(0);
  readonly totalPages = signal(0);
  tableScrollPercent = 0;

  channel: 'ONLINE' | 'POS' = 'ONLINE';
  query = '';
  status = '';
  from = '';
  to = '';

  constructor(
    private readonly orderService: OrderService,
    private readonly payments: OrderPaymentService,
    private readonly route: ActivatedRoute
  ) {}

  ngOnInit(): void {
    const returnOrderId = Number(this.route.snapshot.queryParamMap.get('sepayOrder'));
    if (Number.isInteger(returnOrderId) && returnOrderId > 0) this.channel = 'POS';
    this.load();
    if (Number.isInteger(returnOrderId) && returnOrderId > 0) {
      this.orderService.getSellerOrder(returnOrderId).subscribe({
        next: order => {
          this.selectedOrder.set(order);
          if (order.paymentMethod === 'TRANSFER' && order.paymentStatus === 'UNPAID') {
            this.checkTransfer(order);
          }
        },
        error: err => this.error.set(err?.error?.detail || err?.error?.message || 'Không thể tải đơn vừa thanh toán.')
      });
    }
  }

  load(page = this.page()): void {
    this.loading.set(true);
    this.error.set('');
    this.orderService.searchSeller({
      channel: this.channel,
      status: (this.status || undefined) as OrderStatus | undefined,
      from: this.from || undefined,
      to: this.to || undefined,
      q: this.query.trim() || undefined,
      page,
      size: this.pageSize(),
      sortBy: 'createdAt',
      direction: 'desc'
    }).subscribe({
      next: result => {
        if (page > 0 && result.totalPages === 0) {
          this.load(0);
          return;
        }
        if (page > 0 && result.totalPages > 0 && page >= result.totalPages) {
          this.load(result.totalPages - 1);
          return;
        }
        this.orders.set(result.content);
        this.page.set(result.page);
        this.totalElements.set(result.totalElements);
        this.totalPages.set(result.totalPages);
        const selected = this.selectedOrder();
        if (selected) this.selectedOrder.set(result.content.find(order => order.id === selected.id) ?? null);
        this.loading.set(false);
      },
      error: err => {
        this.orders.set([]);
        this.totalElements.set(0);
        this.totalPages.set(0);
        this.error.set(err?.error?.message || 'Không thể tải danh sách đơn hàng.');
        this.loading.set(false);
      }
    });
  }

  changePageSize(size: number): void {
    this.pageSize.set(size);
    this.load(0);
  }

  select(order: Order): void {
    this.selectedOrder.set(order);
  }

  confirm(order: Order): void {
    this.runAction(order, 'Tiếp nhận và chịu trách nhiệm xử lý đơn này?',
      () => this.orderService.confirm(order.id), 'Đã tiếp nhận đơn hàng.');
  }

  reject(order: Order): void {
    this.runAction(order, 'Từ chối đơn PENDING này?',
      () => this.orderService.reject(order.id), 'Đã từ chối đơn hàng.');
  }

  cancel(order: Order): void {
    this.runAction(order, 'Hủy đơn đã xác nhận? Tồn kho sẽ được hoàn lại.',
      () => this.orderService.cancel(order.id), 'Đã hủy đơn và hoàn tồn kho.');
  }

  collectCod(order: Order): void {
    this.runAction(order, 'Xác nhận đã thu tiền COD cho đơn này?',
      () => this.payments.collectCod(order.id).pipe(map(payment => this.withPayment(order, payment))),
      'Đã ghi nhận thanh toán.');
  }

  startTransfer(order: Order): void {
    this.actioningId.set(order.id);
    this.error.set('');
    this.notice.set('');
    this.payments.startPosTransfer(order.id).subscribe({
      next: payment => {
        this.applyPayment(order, payment, 'Đã tạo yêu cầu chuyển khoản. Đơn sẽ hoàn tất sau khi SePay xác minh giao dịch.');
        if (payment.checkout) this.payments.openCheckout(payment.checkout);
      },
      error: err => {
        this.error.set(err?.error?.detail || err?.error?.message || 'Không thể tạo yêu cầu chuyển khoản.');
        this.actioningId.set(null);
      }
    });
  }

  checkTransfer(order: Order): void {
    this.actioningId.set(order.id);
    this.error.set('');
    this.payments.checkSellerTransfer(order.id).subscribe({
      next: payment => {
        const message = payment.paymentStatus === 'PAID'
          ? 'SePay đã xác nhận thanh toán.'
          : 'SePay chưa xác nhận giao dịch; đơn vẫn chưa thanh toán.';
        this.applyPayment(order, payment, message);
      },
      error: err => {
        this.error.set(err?.error?.detail || err?.error?.message || 'Không thể kiểm tra giao dịch chuyển khoản.');
        this.actioningId.set(null);
      }
    });
  }

  complete(order: Order): void {
    this.runAction(order, 'Xác nhận đã giao đơn hàng?',
      () => this.orderService.complete(order.id), 'Đã hoàn tất đơn hàng.');
  }

  statusLabel(status: OrderStatus): string {
    return ({
      PENDING: 'Chờ tiếp nhận',
      CONFIRMED: 'Đã xác nhận',
      COMPLETED: 'Hoàn tất',
      CANCELLED: 'Đã hủy'
    })[status];
  }

  paymentMethodLabel(method: Order['paymentMethod']): string {
    return ({ COD: 'COD', CASH: 'Tiền mặt', TRANSFER: 'Chuyển khoản' })[method];
  }

  paymentStatusLabel(status: Order['paymentStatus']): string {
    return status === 'PAID' ? 'Đã thanh toán' : 'Chưa thanh toán';
  }

  onOrdersTableScroll(viewport: HTMLElement): void {
    const maxScroll = viewport.scrollWidth - viewport.clientWidth;
    this.tableScrollPercent = maxScroll > 0 ? Math.round(viewport.scrollLeft / maxScroll * 100) : 0;
  }

  setOrdersTableScroll(event: Event, viewport: HTMLElement): void {
    const percent = Number((event.target as HTMLInputElement).value);
    const maxScroll = viewport.scrollWidth - viewport.clientWidth;
    viewport.scrollLeft = maxScroll * percent / 100;
    this.tableScrollPercent = percent;
  }

  private withPayment(order: Order, payment: SellerPaymentResult): Order {
    return {
      ...order,
      paymentStatus: payment.paymentStatus,
      status: payment.orderStatus,
      paymentConfirmedBy: payment.paymentConfirmedBy,
      paymentConfirmedAt: payment.paymentConfirmedAt
    };
  }

  private applyPayment(order: Order, payment: SellerPaymentResult, message: string): void {
    const updated = this.withPayment(order, payment);
    this.selectedOrder.set(updated);
    this.orders.update(orders => orders.map(item => item.id === updated.id ? updated : item));
    this.notice.set(message);
    this.actioningId.set(null);
  }

  private runAction(order: Order, confirmation: string, request: () => Observable<Order>, message: string): void {
    if (!window.confirm(confirmation)) return;
    this.actioningId.set(order.id);
    this.error.set('');
    this.notice.set('');
    request().subscribe({
      next: updated => {
        this.selectedOrder.set(updated);
        this.notice.set(message);
        this.actioningId.set(null);
        this.load();
      },
      error: err => {
        this.error.set(err?.error?.detail || err?.error?.message || 'Không thể cập nhật trạng thái đơn hàng.');
        this.actioningId.set(null);
      }
    });
  }
}
