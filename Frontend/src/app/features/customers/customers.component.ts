import { Component, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Customer } from '../../core/models/customer.model';
import { CustomerService } from '../../core/services/customer.service';

@Component({
  selector: 'app-customers',
  standalone: true,
  imports: [FormsModule],
  templateUrl: './customers.component.html'
})
export class CustomersComponent implements OnInit {
  readonly customers = signal<Customer[]>([]);
  query = '';
  readonly form: Customer = { name: '', phone: '', email: '', address: '', tier: 'STANDARD' };

  constructor(private readonly customerService: CustomerService) {}
  ngOnInit(): void { this.search(); }
  search(): void { this.customerService.search(this.query).subscribe(items => this.customers.set(items)); }
  create(): void {
    if (!this.form.name?.trim()) return;
    this.customerService.create({ ...this.form }).subscribe(() => {
      this.form.name = ''; this.form.phone = ''; this.form.email = ''; this.form.address = '';
      this.search();
    });
  }
}
