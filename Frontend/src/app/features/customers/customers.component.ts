import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Customer } from '../../core/models/customer.model';
import { CustomerService } from '../../core/services/customer.service';
import { NavbarComponent } from '../../shared/components/navbar/navbar.component';

@Component({
  selector: 'app-customers',
  standalone: true,
  imports: [FormsModule, NavbarComponent],
  templateUrl: './customers.component.html'
})
export class CustomersComponent implements OnInit {
  readonly customers = signal<Customer[]>([]);
  readonly error = signal('');
  query = '';
  readonly form: Customer = { name: '', phone: '', address: '', tier: 'STANDARD' };

  constructor(private readonly customerService: CustomerService) {}
  ngOnInit(): void { this.search(); }
  search(): void {
    this.error.set('');
    this.customerService.search(this.query).subscribe({
      next: items => this.customers.set(items),
      error: () => this.error.set('Không thể tải danh sách khách hàng.')
    });
  }
  create(): void {
    if (!this.form.name.trim() || !this.form.phone?.trim()) return;
    this.error.set('');
    this.customerService.create({ ...this.form }).subscribe({
      next: () => {
        this.form.name = '';
        this.form.phone = '';
        this.form.address = '';
        this.search();
      },
      error: (response: HttpErrorResponse) => this.error.set(response.status === 409
        ? 'Số điện thoại đã được sử dụng.' : 'Không thể thêm khách hàng.')
    });
  }
}
