import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, OnInit, computed, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Customer } from '../../../core/models/customer.model';
import { Order, PaymentMethod, PosOrderRequest } from '../../../core/models/order.model';
import { SportProduct, ProductVariant } from '../../../core/models/sport-product.model';
import { CustomerService } from '../../../core/services/customer.service';
import { OrderService } from '../../../core/services/order.service';
import { ProductService } from '../../../core/services/product.service';
import { SellerPaginationComponent } from '../../seller/seller-pagination.component';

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
  imports: [CurrencyPipe, DatePipe, FormsModule, RouterLink, SellerPaginationComponent],
  templateUrl: './cart-checkout.component.html'
})
export class CartCheckoutComponent implements OnInit {
  readonly products = signal<SportProduct[]>([]);
  readonly cart = signal<PosCartLine[]>([]);
  readonly customers = signal<Customer[]>([]);
  readonly selectedCustomer = signal<Customer | null>(null);
  readonly receipt = signal<Order | null>(null);
  readonly loading = signal(true);
  readonly loadingCustomers = signal(false);
  readonly submitting = signal(false);
  readonly showCustomerForm = signal(false);
  readonly error = signal('');
  readonly success = signal('');
  readonly searchTerm = signal('');
  readonly customerQuery = signal('');
  readonly productPage = signal(0);
  readonly productPageSize = signal(10);
  readonly productTotalElements = signal(0);
  readonly productTotalPages = signal(0);
  readonly customerPage = signal(0);
  readonly customerPageSize = signal(10);
  readonly customerTotalElements = signal(0);
  readonly customerTotalPages = signal(0);

  readonly filteredProducts = computed(() => this.products());
  readonly subtotal = computed(() => this.cart().reduce((sum, line) => sum + line.unitPrice * line.quantity, 0));
  readonly totalQuantity = computed(() => this.cart().reduce((sum, line) => sum + line.quantity, 0));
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

  loadProducts(page = 0): void {
    this.loading.set(true);
    this.productService.searchSellerPage({
      q: this.searchTerm().trim(), page, size: this.productPageSize(), sortBy: 'name', direction: 'asc'
    }).subscribe({
      next: result => {
        this.products.set(result.content);
        this.productPage.set(result.page);
        this.productTotalElements.set(result.totalElements);
        this.productTotalPages.set(result.totalPages);
        this.loading.set(false);
      },
      error: err => {
        this.products.set([]);
        this.productTotalElements.set(0);
        this.productTotalPages.set(0);
        this.error.set(err?.error?.message || 'Không thể tải danh sách sản phẩm.');
        this.loading.set(false);
      }
    });
  }

  changeProductPageSize(size: number): void {
    this.productPageSize.set(size);
    this.loadProducts(0);
  }

  price(product: SportProduct, variant: ProductVariant): number {
    return Number(variant.priceOverride ?? product.basePrice ?? 0);
  }

  addToCart(product: SportProduct, variant: ProductVariant): void {
    if (variant.id == null || variant.stock <= 0) return;
    const lines = this.cart();
    const current = lines.find(line => line.variantId === variant.id);
    if (current && current.quantity >= variant.stock) {
      this.error.set(`SKU ${variant.sku} chỉ còn ${variant.stock} sản phẩm.`);
      return;
    }
    this.error.set('');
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
    if (next <= 0) {
      this.removeFromCart(variantId);
      return;
    }
    if (next > line.stock) {
      this.error.set(`SKU ${line.sku} chỉ còn ${line.stock} sản phẩm.`);
      return;
    }
    this.error.set('');
    this.cart.set(this.cart().map(item => item.variantId === variantId ? { ...item, quantity: next } : item));
  }

  removeFromCart(variantId: number): void {
    this.cart.set(this.cart().filter(line => line.variantId !== variantId));
  }

  setDiscount(value: number): void {
    this.discountAmount.set(Number(value) || 0);
  }

  searchCustomers(page = 0): void {
    this.loadingCustomers.set(true);
    this.customerService.searchSeller(this.customerQuery().trim(), page, this.customerPageSize()).subscribe({
      next: result => {
        this.customers.set(result.content);
        this.customerPage.set(result.page);
        this.customerTotalElements.set(result.totalElements);
        this.customerTotalPages.set(result.totalPages);
        this.loadingCustomers.set(false);
      },
      error: err => {
        this.customers.set([]);
        this.customerTotalElements.set(0);
        this.customerTotalPages.set(0);
        this.error.set(err?.error?.message || 'Không thể tìm khách hàng.');
        this.loadingCustomers.set(false);
      }
    });
  }

  changeCustomerPageSize(size: number): void {
    this.customerPageSize.set(size);
    this.searchCustomers(0);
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
    if (this.cart().length === 0 || this.submitting()) return;
    if (this.discountAmount() < 0 || this.discountAmount() > this.subtotal()) {
      this.error.set('Khoản giảm giá phải từ 0 đến không vượt quá tiền hàng.');
      return;
    }
    if (!window.confirm(`Xác nhận đã nhận thanh toán ${this.total().toLocaleString('vi-VN')} đ và tạo hóa đơn?`)) return;

    const request: PosOrderRequest = {
      customerId: this.selectedCustomer()?.id ?? null,
      items: this.cart().map(line => ({ variantId: line.variantId, quantity: line.quantity })),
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
}
