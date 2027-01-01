import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Customer } from '../../core/models/customer.model';
import { Order } from '../../core/models/order.model';
import { CustomerService } from '../../core/services/customer.service';

@Component({
  selector: 'app-customers',
  standalone: true,
  imports: [CurrencyPipe, DatePipe, FormsModule],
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
  query = '';
  form: Customer = { name: '', phone: '', address: '', tier: 'STANDARD' };

  constructor(private readonly customerService: CustomerService) {}
  ngOnInit(): void { this.search(); }

  search(): void {
    this.loading.set(true);
    this.error.set('');
    this.customerService.search(this.query.trim()).subscribe({
      next: items => { this.customers.set(items); this.loading.set(false); },
      error: err => { this.error.set(err?.error?.message || 'Không thể tải danh sách khách hàng.'); this.loading.set(false); }
    });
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
        this.search();
        this.loadHistory(customer);
      },
      error: err => {
        this.error.set(err?.error?.message || 'Không thể tạo khách hàng.');
        this.saving.set(false);
      }
    });
  }

  loadHistory(customer: Customer): void {
    if (customer.id == null) return;
    this.selectedCustomer.set(customer);
    this.loadingOrders.set(true);
    this.customerService.getOrders(customer.id).subscribe({
      next: orders => { this.customerOrders.set(orders); this.loadingOrders.set(false); },
      error: err => { this.error.set(err?.error?.message || 'Không thể tải lịch sử mua hàng.'); this.loadingOrders.set(false); }
    });
  }
}
