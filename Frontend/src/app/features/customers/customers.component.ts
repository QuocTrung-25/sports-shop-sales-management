import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Customer } from '../../core/models/customer.model';
import { Order } from '../../core/models/order.model';
import { CustomerService } from '../../core/services/customer.service';
import { SellerPaginationComponent } from '../seller/seller-pagination.component';

@Component({
  selector: 'app-customers',
  standalone: true,
  imports: [CurrencyPipe, DatePipe, FormsModule, SellerPaginationComponent],
  templateUrl: './customers.component.html'
})
export class CustomersComponent implements OnInit {
  readonly customers = signal<Customer[]>([]);
  readonly selectedCustomer = signal<Customer | null>(null);
  readonly customerOrders = signal<Order[]>([]);
  readonly loading = signal(false);
  readonly saving = signal(false);
  readonly loadingOrders = signal(false);
  readonly error = signal('');
  readonly success = signal('');
  readonly page = signal(0);
  readonly pageSize = signal(10);
  readonly totalElements = signal(0);
  readonly totalPages = signal(0);
  readonly historyPage = signal(0);
  readonly historyPageSize = signal(10);
  readonly historyTotalElements = signal(0);
  readonly historyTotalPages = signal(0);
  query = '';
  form: Customer = { name: '', phone: '', address: '', tier: 'STANDARD' };

  constructor(private readonly customerService: CustomerService) {}
  ngOnInit(): void { this.search(); }

  search(page = 0): void {
    this.loading.set(true);
    this.error.set('');
    this.customerService.searchSeller(this.query.trim(), page, this.pageSize()).subscribe({
      next: result => {
        this.customers.set(result.content);
        this.page.set(result.page);
        this.totalElements.set(result.totalElements);
        this.totalPages.set(result.totalPages);
        this.loading.set(false);
      },
      error: err => {
        this.customers.set([]);
        this.totalElements.set(0);
        this.totalPages.set(0);
        this.error.set(err?.error?.message || 'Không thể tải danh sách khách hàng.');
        this.loading.set(false);
      }
    });
  }

  changePageSize(size: number): void {
    this.pageSize.set(size);
    this.search(0);
  }

  create(): void {
    if (!this.form.name?.trim() || !this.form.phone?.trim()) {
      this.error.set('Vui lòng nhập họ tên và số điện thoại.');
      return;
    }
    this.saving.set(true);
    this.error.set('');
    this.success.set('');
    this.customerService.create({
      name: this.form.name.trim(),
      phone: this.form.phone.trim(),
      address: this.form.address?.trim() || undefined
    }).subscribe({
      next: customer => {
        this.form = { name: '', phone: '', address: '', tier: 'STANDARD' };
        this.selectedCustomer.set(customer);
        this.success.set(`Đã tạo hồ sơ khách hàng ${customer.name}.`);
        this.saving.set(false);
        this.search(0);
        this.loadHistory(customer);
      },
      error: err => {
        this.error.set(err?.error?.message || 'Không thể tạo khách hàng.');
        this.saving.set(false);
      }
    });
  }

  loadHistory(customer: Customer, page = 0): void {
    if (customer.id == null) return;
    this.selectedCustomer.set(customer);
    this.loadingOrders.set(true);
    this.customerService.getSellerOrders(customer.id, page, this.historyPageSize()).subscribe({
      next: result => {
        this.customerOrders.set(result.content);
        this.historyPage.set(result.page);
        this.historyTotalElements.set(result.totalElements);
        this.historyTotalPages.set(result.totalPages);
        this.loadingOrders.set(false);
      },
      error: err => {
        this.customerOrders.set([]);
        this.historyTotalElements.set(0);
        this.historyTotalPages.set(0);
        this.error.set(err?.error?.message || 'Không thể tải lịch sử mua hàng.');
        this.loadingOrders.set(false);
      }
    });
  }

  changeHistoryPageSize(size: number): void {
    this.historyPageSize.set(size);
    const customer = this.selectedCustomer();
    if (customer) this.loadHistory(customer, 0);
  }
}
