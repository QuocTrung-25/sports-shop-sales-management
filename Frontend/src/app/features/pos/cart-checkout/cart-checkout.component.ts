import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, OnInit, computed, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Customer } from '../../../core/models/customer.model';
import { Order, PaymentMethod, PosOrderRequest } from '../../../core/models/order.model';
import { SportProduct, ProductVariant, variantPosPrice } from '../../../core/models/sport-product.model';
import { CustomerService } from '../../../core/services/customer.service';
import { OrderService } from '../../../core/services/order.service';
import { ProductService } from '../../../core/services/product.service';

interface PosCartLine {
  variantId: number;
  sku: string;
  productName: string;
  sport: string;
  sizeLabel: string;
  unitPrice: number;
  stock: number;
  quantity: number;
}

@Component({
  selector: 'app-cart-checkout',
  standalone: true,
  imports: [CurrencyPipe, DatePipe, FormsModule, RouterLink],
  templateUrl: './cart-checkout.component.html'
})
export class CartCheckoutComponent implements OnInit {
  readonly products = signal<SportProduct[]>([]);
  readonly cart = signal<PosCartLine[]>([]);
  readonly invalidQuantityIds = signal<Set<number>>(new Set());
  readonly customers = signal<Customer[]>([]);
  readonly selectedCustomer = signal<Customer | null>(null);
  readonly receipt = signal<Order | null>(null);
  readonly loading = signal(true);
  readonly loadingCustomers = signal(false);
  readonly submitting = signal(false);
  readonly showCustomerForm = signal(false);
  readonly error = signal('');
  readonly productLoadError = signal('');
  readonly success = signal('');
  readonly searchTerm = signal('');
  readonly customerQuery = signal('');

  readonly filteredProducts = computed(() => {
    const query = this.searchTerm().trim().toLocaleLowerCase();
    const products = this.products();
    if (!query) return products;
    return products.filter(product =>
      product.name.toLocaleLowerCase().includes(query) ||
      product.sport.toLocaleLowerCase().includes(query) ||
      product.brand.toLocaleLowerCase().includes(query) ||
      (product.variants || []).some(variant => variant.sku.toLocaleLowerCase().includes(query))
    );
  });
  readonly subtotal = computed(() => this.cart().reduce((sum, line) => sum + line.unitPrice * line.quantity, 0));
  readonly totalQuantity = computed(() => this.cart().reduce((sum, line) => sum + line.quantity, 0));
  readonly hasOrderableItems = computed(() => this.cart().some(line => line.quantity > 0));
  readonly hasInvalidQuantity = computed(() => this.invalidQuantityIds().size > 0);
  readonly discountAmount = signal(0);
  readonly total = computed(() => Math.max(0, this.subtotal() - Number(this.discountAmount() || 0)));

  paymentMethod: Exclude<PaymentMethod, 'COD'> = 'CASH';
  customerForm: Customer = { name: '', phone: '', address: '', tier: 'STANDARD' };
  private checkoutKey: string | null = null;

  constructor(
    private readonly productService: ProductService,
    private readonly customerService: CustomerService,
    private readonly orderService: OrderService
  ) {}

  ngOnInit(): void {
    this.loadProducts();
  }

  loadProducts(): void {
    this.loading.set(true);
    this.productLoadError.set('');
    this.productService.getSellerProducts('POS').subscribe({
      next: products => {
        this.products.set(products.filter(product => product.active !== false));
        this.refreshCartStocks(products);
        this.loading.set(false);
      },
      error: err => {
        this.productLoadError.set(err?.error?.detail || err?.error?.message || 'Không thể tải danh sách sản phẩm. Vui lòng thử lại.');
        this.loading.set(false);
      }
    });
  }

  price(product: SportProduct, variant: ProductVariant): number {
    return Number(variantPosPrice(product, variant) ?? 0);
  }

  addToCart(product: SportProduct, variant: ProductVariant): void {
    if (variant.id == null) return;
    if (variant.stock <= 0) {
      this.success.set('');
      this.error.set(`SKU ${variant.sku} hiện đã hết hàng.`);
      return;
    }
    const lines = this.cart();
    const current = lines.find(line => line.variantId === variant.id);
    if (current && current.quantity >= variant.stock) {
      this.success.set('');
      this.error.set(`SKU ${variant.sku} chỉ còn ${variant.stock} sản phẩm.`);
      return;
    }
    this.success.set('');
    this.clearInvalidQuantity(variant.id);
    if (this.invalidQuantityIds().size === 0) this.error.set('');
    if (current) {
      this.cart.set(lines.map(line => line.variantId === variant.id
        ? { ...line, quantity: line.quantity + 1 }
        : line));
      return;
    }
    this.cart.set([...lines, {
      variantId: variant.id,
      sku: variant.sku,
      productName: product.name,
      sport: product.sport,
      sizeLabel: variant.sizeLabel,
      unitPrice: this.price(product, variant),
      stock: variant.stock,
      quantity: 1
    }]);
  }

  changeQuantity(variantId: number, quantity: number): void {
    const line = this.cart().find(item => item.variantId === variantId);
    if (!line) return;
    const next = Math.trunc(Number(quantity));
    if (!Number.isFinite(next) || next < 0) {
      this.markQuantityInvalid(variantId, 'Số lượng không được âm.');
      return;
    }
    if (next > line.stock) {
      this.markQuantityInvalid(variantId, `SKU ${line.sku} chỉ còn ${line.stock} sản phẩm.`);
      return;
    }
    this.success.set('');
    this.clearInvalidQuantity(variantId);
    if (this.invalidQuantityIds().size === 0) this.error.set('');
    this.cart.set(this.cart().map(item => item.variantId === variantId ? { ...item, quantity: next } : item));
    this.clampDiscountToSubtotal();
  }

  removeFromCart(variantId: number): void {
    this.cart.set(this.cart().filter(line => line.variantId !== variantId));
    this.clearInvalidQuantity(variantId);
    this.success.set('');
    if (this.invalidQuantityIds().size === 0) this.error.set('');
    this.clampDiscountToSubtotal();
  }

  setDiscount(value: number): void {
    const discount = Number(value);
    this.discountAmount.set(Number.isFinite(discount)
      ? Math.min(Math.max(0, discount), this.subtotal())
      : 0);
  }

  searchCustomers(): void {
    this.loadingCustomers.set(true);
    this.customerService.search(this.customerQuery().trim()).subscribe({
      next: customers => {
        this.customers.set(customers);
        this.loadingCustomers.set(false);
      },
      error: err => {
        this.error.set(err?.error?.message || 'Không thể tìm khách hàng.');
        this.loadingCustomers.set(false);
      }
    });
  }

  selectCustomer(customer: Customer): void {
    this.selectedCustomer.set(customer);
    this.customers.set([]);
    this.showCustomerForm.set(false);
  }

  clearCustomer(): void {
    this.selectedCustomer.set(null);
    this.customerQuery.set('');
    this.customers.set([]);
  }

  createCustomer(): void {
    if (!this.customerForm.name?.trim() || !this.customerForm.phone?.trim()) {
      this.error.set('Vui lòng nhập họ tên và số điện thoại khách hàng.');
      return;
    }
    this.customerService.create({
      name: this.customerForm.name.trim(),
      phone: this.customerForm.phone.trim(),
      address: this.customerForm.address?.trim() || undefined
    }).subscribe({
      next: customer => {
        this.selectCustomer(customer);
        this.customerForm = { name: '', phone: '', address: '', tier: 'STANDARD' };
        this.error.set('');
        this.success.set('Đã tạo và chọn khách hàng.');
      },
      error: err => this.error.set(err?.error?.message || 'Không thể tạo khách hàng.')
    });
  }

  checkout(): void {
    const orderableItems = this.cart().filter(line => line.quantity > 0);
    if (orderableItems.length === 0 || this.submitting()) return;
    if (this.hasInvalidQuantity()) {
      this.error.set('Hãy sửa số lượng vượt quá tồn kho trước khi thanh toán.');
      return;
    }
    if (this.discountAmount() < 0 || this.discountAmount() > this.subtotal()) {
      this.error.set('Khoản giảm giá phải từ 0 đến không vượt quá tiền hàng.');
      return;
    }
    if (!window.confirm(`Xác nhận đã nhận thanh toán ${this.total().toLocaleString('vi-VN')} đ và tạo hóa đơn?`)) return;

    const request: PosOrderRequest = {
      customerId: this.selectedCustomer()?.id ?? null,
      items: orderableItems.map(line => ({ variantId: line.variantId, quantity: line.quantity })),
      discountAmount: Number(this.discountAmount() || 0),
      paymentMethod: this.paymentMethod,
      paymentConfirmed: true
    };
    this.checkoutKey ??= this.newRequestKey();
    this.submitting.set(true);
    this.error.set('');
    this.success.set('');
    this.orderService.checkoutPos(request, this.checkoutKey).subscribe({
      next: order => {
        this.receipt.set(order);
        this.cart.set([]);
        this.invalidQuantityIds.set(new Set());
        this.discountAmount.set(0);
        this.checkoutKey = null;
        this.success.set(`Đã thanh toán và tạo hóa đơn ${order.orderCode}.`);
        this.submitting.set(false);
        this.loadProducts();
      },
      error: err => {
        this.error.set(err?.error?.message || 'Thanh toán chưa thành công. Vui lòng kiểm tra lại và thử lại.');
        this.submitting.set(false);
        this.loadProducts();
      }
    });
  }

  printReceipt(): void {
    window.print();
  }

  private newRequestKey(): string {
    return globalThis.crypto?.randomUUID?.() ?? `${Date.now()}-${Math.random().toString(36).slice(2)}`;
  }

  private clampDiscountToSubtotal(): void {
    this.discountAmount.set(Math.min(Math.max(0, this.discountAmount()), this.subtotal()));
  }

  private markQuantityInvalid(variantId: number, message: string): void {
    this.invalidQuantityIds.update(current => new Set(current).add(variantId));
    this.success.set('');
    this.error.set(message);
  }

  private clearInvalidQuantity(variantId: number): void {
    this.invalidQuantityIds.update(current => {
      if (!current.has(variantId)) return current;
      const next = new Set(current);
      next.delete(variantId);
      return next;
    });
    if (this.invalidQuantityIds().size > 0) {
      this.error.set('Sửa các số lượng vượt quá tồn kho trước khi thanh toán.');
    }
  }

  private refreshCartStocks(products: SportProduct[]): void {
    const stockByVariant = new Map<number, number>();
    for (const product of products) {
      for (const variant of product.variants ?? []) {
        if (variant.id != null) stockByVariant.set(variant.id, variant.stock);
      }
    }
    this.cart.update(lines => lines.map(line => {
      const stock = stockByVariant.get(line.variantId);
      return stock == null ? line : { ...line, stock };
    }));
    this.invalidQuantityIds.update(current => {
      const next = new Set(current);
      for (const line of this.cart()) {
        if (line.quantity > line.stock) next.add(line.variantId);
      }
      return next;
    });
  }
}
