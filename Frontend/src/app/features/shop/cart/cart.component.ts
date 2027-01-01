import { CurrencyPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, ElementRef, OnInit, ViewChild, computed, signal } from '@angular/core';
import { takeUntilDestroyed, toObservable } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { catchError, finalize, forkJoin, map, of, switchMap } from 'rxjs';
import { CartLine } from '../../../core/models/cart.model';
import { OnlineOrderRequest, OnlineOrder, OrderPaymentMethod } from '../../../core/models/order.model';
import { SportProduct } from '../../../core/models/sport-product.model';
import { AuthService } from '../../../core/services/auth.service';
import { CartService } from '../../../core/services/cart.service';
import { OrderPaymentService, SepayQrMethod } from '../../../core/services/order-payment.service';
import { OrderService } from '../../../core/services/order.service';
import { ProductService } from '../../../core/services/product.service';

@Component({
  selector: 'app-cart',
  standalone: true,
  imports: [CurrencyPipe, ReactiveFormsModule, RouterLink],
  templateUrl: './cart.component.html',
  styleUrls: ['./cart.component.scss', '../../../shared/styles/success-dialog.scss']
})
export class CartComponent implements OnInit {
  @ViewChild('orderSuccessDialog') private orderSuccessDialog?: ElementRef<HTMLDialogElement>;
  readonly error = signal('');
  readonly submitting = signal(false);
  readonly placedOrder = signal<OnlineOrder | null>(null);
  readonly pendingSepay = signal<string | null>(null);
  readonly checkingSepay = signal(false);
  readonly sepayMessage = signal('');
  private readonly catalogProducts = signal(new Map<number, SportProduct | null>());
  private readonly productIds = toObservable(computed(
    () => [...new Set(this.cart.lines().map(line => line.productId))],
    { equal: (previous, next) => previous.length === next.length && previous.every((id, index) => id === next[index]) }
  ));
  readonly hasStockIssues = computed(() => this.cart.selectedLines().some(line => line.quantity > line.stock));
  readonly statusLabels: Record<OnlineOrder['status'], string> = {
    PENDING: 'Chờ xác nhận', CONFIRMED: 'Đã xác nhận', COMPLETED: 'Đã hoàn tất', CANCELLED: 'Đã hủy'
  };
  readonly paymentLabels: Record<OrderPaymentMethod, string> = {
    COD: 'Thanh toán khi nhận hàng (COD)',
    TRANSFER: 'Thanh toán online qua SePay (Sandbox)'
  };
  readonly shipping = new FormGroup({
    recipientName: new FormControl('', {
      nonNullable: true, validators: [Validators.required, Validators.maxLength(150)]
    }),
    recipientPhone: new FormControl('', {
      nonNullable: true, validators: [Validators.required, Validators.maxLength(20)]
    }),
    recipientEmail: new FormControl('', {
      nonNullable: true, validators: [Validators.required, Validators.email, Validators.maxLength(150)]
    }),
    shippingAddress: new FormControl('', {
      nonNullable: true, validators: [Validators.required, Validators.maxLength(255)]
    }),
    note: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(500)] }),
    paymentMethod: new FormControl<OrderPaymentMethod>('COD', { nonNullable: true }),
    sepayMethod: new FormControl<SepayQrMethod>('BANK_TRANSFER', { nonNullable: true })
  });
  private recipientDefaults = { recipientName: '', recipientPhone: '', recipientEmail: '' };
  private lastAttempt?: { details: string; requestId: string };

  constructor(
    readonly cart: CartService,
    readonly auth: AuthService,
    private readonly orders: OrderService,
    private readonly payments: OrderPaymentService,
    private readonly products: ProductService,
    private readonly destroyRef: DestroyRef,
    private readonly router: Router,
    private readonly route: ActivatedRoute
  ) {}

  ngOnInit(): void {
    this.prefillRecipient();
    void this.cart.refresh();
    const checkout = this.route.snapshot.queryParamMap.get('sepayCheckout');
    if (checkout) {
      this.pendingSepay.set(checkout);
      this.checkSepay();
    }
    this.productIds.pipe(
      switchMap(ids => ids.length ? forkJoin(ids.map(id => this.products.getProduct(id).pipe(
        map(product => [id, product] as const),
        catchError(() => of([id, null] as const))
      ))) : of([])),
      takeUntilDestroyed(this.destroyRef)
    ).subscribe(entries => this.catalogProducts.set(new Map(entries)));
  }

  private prefillRecipient(): void {
    const buyer = this.auth.session();
    if (buyer?.role !== 'ROLE_CUSTOMER') return;

    this.auth.profile().pipe(
      catchError(() => of(null)),
      takeUntilDestroyed(this.destroyRef)
    ).subscribe(profile => {
      if (!profile || this.auth.session() !== buyer || profile.username !== buyer.username) return;
      this.recipientDefaults = {
        recipientName: profile.fullName,
        recipientPhone: profile.phone ?? '',
        recipientEmail: profile.email
      };
      const controls = this.shipping.controls;
      if (controls.recipientName.pristine) controls.recipientName.setValue(this.recipientDefaults.recipientName);
      if (controls.recipientPhone.pristine) controls.recipientPhone.setValue(this.recipientDefaults.recipientPhone);
      if (controls.recipientEmail.pristine) controls.recipientEmail.setValue(this.recipientDefaults.recipientEmail);
    });
  }

  async updateQuantity(line: CartLine, input: HTMLInputElement): Promise<void> {
    const quantity = input.valueAsNumber;
    if (!Number.isSafeInteger(quantity) || quantity < 1 || quantity > line.stock) {
      this.error.set(`Nhập số nguyên từ 1 đến ${line.stock} cho ${line.productName}.`);
      input.value = String(line.quantity);
      return;
    }
    this.error.set('');
    if (!await this.cart.updateQuantity(line.id, quantity)) input.value = String(line.quantity);
  }

  stepQuantity(line: CartLine, step: number): void {
    const quantity = step < 0 ? Math.min(line.quantity + step, line.stock) : line.quantity + step;
    this.error.set('');
    void this.cart.updateQuantity(line.id, quantity);
  }

  async selectLine(line: CartLine, input: HTMLInputElement): Promise<void> {
    this.error.set('');
    if (!await this.cart.setSelected(line.id, input.checked)) input.checked = line.selected;
  }

  sizesFor(line: CartLine) {
    return this.catalogProducts().get(line.productId)?.variants?.filter(variant => variant.id && variant.id !== line.variantId) ?? [];
  }

  async changeSize(line: CartLine, select: HTMLSelectElement): Promise<void> {
    this.error.set('');
    if (!await this.cart.changeVariant(line.id, Number(select.value))) select.value = String(line.variantId);
  }

  remove(line: CartLine): void {
    this.error.set('');
    void this.cart.remove(line.id);
  }

  submit(): void {
    const buyer = this.auth.session();
    if (!buyer) {
      this.router.navigate(['/login'], { queryParams: { returnTo: '/shop/cart' } });
      return;
    }
    const selectedLines = this.cart.selectedLines();
    if (this.submitting() || this.checkingSepay() || this.cart.busy() || !this.cart.ready() || this.hasStockIssues()
        || this.shipping.invalid || buyer.role !== 'ROLE_CUSTOMER' || !selectedLines.length) return;

    const { recipientName, recipientPhone, recipientEmail, shippingAddress, note, paymentMethod, sepayMethod } =
      this.shipping.getRawValue();
    const draft: Omit<OnlineOrderRequest, 'requestId'> = {
      recipientName: recipientName.trim(),
      recipientPhone: recipientPhone.trim(),
      recipientEmail: recipientEmail.trim(),
      shippingAddress: shippingAddress.trim(),
      note: note.trim(),
      paymentMethod,
      items: selectedLines.map(line => ({ variantId: line.variantId, quantity: line.quantity }))
    };
    if (!draft.recipientName || !draft.recipientPhone || !draft.recipientEmail || !draft.shippingAddress) {
      this.error.set('Vui lòng điền đầy đủ thông tin nhận hàng.');
      return;
    }
    const details = JSON.stringify([buyer.username, draft, paymentMethod === 'TRANSFER' ? sepayMethod : null]);
    if (this.lastAttempt?.details !== details) {
      this.lastAttempt = { details, requestId: crypto.randomUUID() };
    }

    this.error.set('');
    this.placedOrder.set(null);
    this.submitting.set(true);
    const orderRequest = { ...draft, requestId: this.lastAttempt.requestId };
    if (paymentMethod === 'TRANSFER') {
      this.payments.startCheckout(orderRequest, sepayMethod)
        .pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.submitting.set(false))).subscribe({
          next: payment => {
            if (this.auth.session() !== buyer) return;
            if (payment.orderId) this.showPaidOrder(payment.orderId);
            else if (payment.checkout) this.payments.openCheckout(payment.checkout);
          },
          error: response => {
            if (this.auth.session() === buyer) this.handleSubmitError(response);
          }
        });
      return;
    }
    this.orders.placeOnlineOrder(orderRequest)
      .pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.submitting.set(false))).subscribe({
        next: order => {
          if (this.auth.session() !== buyer) return;
          void this.cart.refresh();
          this.placedOrder.set(order);
          this.lastAttempt = undefined;
          this.shipping.reset(this.recipientDefaults);
          this.orderSuccessDialog?.nativeElement.showModal();
        },
        error: (response: HttpErrorResponse) => {
          if (this.auth.session() !== buyer) return;
          this.handleSubmitError(response);
        }
      });
  }

  checkSepay(): void {
    const buyer = this.auth.session();
    const checkout = this.pendingSepay();
    if (!buyer || !checkout || this.checkingSepay()) return;

    this.checkingSepay.set(true);
    this.sepayMessage.set('');
    this.payments.checkCheckout(checkout)
      .pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.checkingSepay.set(false))).subscribe({
        next: payment => {
          if (this.auth.session() !== buyer) return;
          if (payment.orderId) {
            this.showPaidOrder(payment.orderId);
          } else if (payment.paymentStatus === 'CANCELLED') {
            this.pendingSepay.set(null);
            this.sepayMessage.set('Giao dịch đã hủy. Giỏ hàng vẫn còn để bạn đặt lại.');
          } else {
            this.sepayMessage.set('SePay chưa xác nhận thanh toán. Đơn hàng chưa được tạo.');
          }
        },
        error: (response: HttpErrorResponse) => {
          if (this.auth.session() !== buyer) return;
          if (response.status === 401 || response.status === 403) this.handleSubmitError(response);
          else this.sepayMessage.set(this.errorMessage(response, 'Chưa kiểm tra được thanh toán SePay. Vui lòng thử lại.'));
        }
      });
  }

  private showPaidOrder(orderId: OnlineOrder['id']): void {
    void this.cart.refresh();
    void this.router.navigate(['/account/orders'], { queryParams: { sepayOrder: orderId }, replaceUrl: true });
  }

  private handleSubmitError(response: HttpErrorResponse): void {
    if (response.status === 401 || response.status === 403) {
      this.auth.clearSession();
      void this.router.navigate(['/login'], { queryParams: { returnTo: this.router.url } });
    } else {
      this.error.set(this.errorMessage(response, 'Không thể xử lý yêu cầu. Vui lòng thử lại.'));
      if (response.status === 409) void this.cart.refresh();
    }
  }

  private errorMessage(response: HttpErrorResponse, fallback: string): string {
    const body = response.error;
    if (typeof body === 'string' && body.trim()) return body;
    const detail = body?.detail || body?.message || body?.title;
    if (typeof detail === 'string' && detail.trim()) return detail;
    return response.status ? `${fallback} (HTTP ${response.status})` : fallback;
  }
}
