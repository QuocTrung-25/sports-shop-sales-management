import { CurrencyPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, OnInit, computed, signal } from '@angular/core';
import { takeUntilDestroyed, toObservable } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { catchError, finalize, forkJoin, map, of, switchMap } from 'rxjs';
import { CartLine } from '../../../core/models/cart.model';
import { OnlineOrderRequest, Order, OrderPaymentMethod } from '../../../core/models/order.model';
import { SportProduct } from '../../../core/models/sport-product.model';
import { AuthService } from '../../../core/services/auth.service';
import { CartService } from '../../../core/services/cart.service';
import { OrderService } from '../../../core/services/order.service';
import { ProductService } from '../../../core/services/product.service';
import { NavbarComponent } from '../../../shared/components/navbar/navbar.component';

@Component({
  selector: 'app-cart',
  standalone: true,
  imports: [CurrencyPipe, ReactiveFormsModule, RouterLink, NavbarComponent],
  templateUrl: './cart.component.html',
  styleUrl: './cart.component.scss'
})
export class CartComponent implements OnInit {
  readonly error = signal('');
  readonly submitting = signal(false);
  readonly placedOrder = signal<Order | null>(null);
  private readonly catalogProducts = signal(new Map<string, SportProduct | null>());
  private readonly productIds = toObservable(computed(
    () => [...new Set(this.cart.lines().map(line => line.productId))],
    { equal: (previous, next) => previous.length === next.length && previous.every((id, index) => id === next[index]) }
  ));
  readonly hasStockIssues = computed(() => this.cart.selectedLines().some(line => line.quantity > line.stock));
  readonly statusLabels: Record<Order['status'], string> = {
    PENDING: 'Chờ xác nhận', CONFIRMED: 'Đã xác nhận', COMPLETED: 'Đã hoàn tất', CANCELLED: 'Đã hủy'
  };
  readonly paymentLabels: Record<OrderPaymentMethod, string> = {
    COD: 'Thanh toán khi nhận hàng (COD)',
    TRANSFER: 'Chuyển khoản'
  };
  readonly shipping = new FormGroup({
    recipientName: new FormControl('', {
      nonNullable: true, validators: [Validators.required, Validators.maxLength(150)]
    }),
    recipientPhone: new FormControl('', {
      nonNullable: true, validators: [Validators.required, Validators.maxLength(20)]
    }),
    shippingAddress: new FormControl('', {
      nonNullable: true, validators: [Validators.required, Validators.maxLength(255)]
    }),
    note: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(500)] }),
    paymentMethod: new FormControl<OrderPaymentMethod>('COD', { nonNullable: true })
  });
  private lastAttempt?: { details: string; requestId: string };

  constructor(
    readonly cart: CartService,
    readonly auth: AuthService,
    private readonly orders: OrderService,
    private readonly products: ProductService,
    private readonly destroyRef: DestroyRef,
    private readonly router: Router
  ) {}

  ngOnInit(): void {
    void this.cart.refresh();
    this.productIds.pipe(
      switchMap(ids => ids.length ? forkJoin(ids.map(id => this.products.getProduct(id).pipe(
        map(product => [id, product] as const),
        catchError(() => of([id, null] as const))
      ))) : of([])),
      takeUntilDestroyed(this.destroyRef)
    ).subscribe(entries => this.catalogProducts.set(new Map(entries)));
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
    if (!await this.cart.changeVariant(line.id, select.value)) select.value = line.variantId;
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
    if (this.submitting() || this.cart.busy() || !this.cart.ready() || this.hasStockIssues()
        || this.shipping.invalid || buyer.role !== 'ROLE_CUSTOMER' || !selectedLines.length) return;

    const { recipientName, recipientPhone, shippingAddress, note, paymentMethod } = this.shipping.getRawValue();
    const draft: Omit<OnlineOrderRequest, 'requestId'> = {
      recipientName: recipientName.trim(),
      recipientPhone: recipientPhone.trim(),
      shippingAddress: shippingAddress.trim(),
      note: note.trim(),
      paymentMethod,
      items: selectedLines.map(line => ({ variantId: line.variantId, quantity: line.quantity }))
    };
    if (!draft.recipientName || !draft.recipientPhone || !draft.shippingAddress) {
      this.error.set('Vui lòng điền đầy đủ thông tin nhận hàng.');
      return;
    }
    const details = JSON.stringify([buyer.username, draft]);
    if (this.lastAttempt?.details !== details) {
      this.lastAttempt = { details, requestId: crypto.randomUUID() };
    }

    this.error.set('');
    this.placedOrder.set(null);
    this.submitting.set(true);
    this.orders.placeOnlineOrder({ ...draft, requestId: this.lastAttempt.requestId })
      .pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.submitting.set(false))).subscribe({
        next: order => {
          if (this.auth.session() !== buyer) return;
          void this.cart.refresh();
          this.placedOrder.set(order);
          this.lastAttempt = undefined;
          this.shipping.reset();
        },
        error: (response: HttpErrorResponse) => {
          if (this.auth.session() !== buyer) return;
          if (response.status === 401 || response.status === 403) {
            this.auth.clearSession();
            this.router.navigate(['/login'], { queryParams: { returnTo: '/shop/cart' } });
          } else {
            this.error.set(response.error?.detail ?? 'Không thể gửi đơn hàng. Vui lòng thử lại.');
            if (response.status === 409) void this.cart.refresh();
          }
        }
      });
  }
}
