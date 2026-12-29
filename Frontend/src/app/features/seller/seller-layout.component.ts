import { Component } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';

@Component({
  selector: 'app-seller-layout',
  standalone: true,
  imports: [RouterLink, RouterLinkActive, RouterOutlet],
  templateUrl: './seller-layout.component.html'
})
export class SellerLayoutComponent {
  constructor(public readonly auth: AuthService, private readonly router: Router) {}

  get pageTitle(): string {
    const path = this.router.url.split(/[?#]/)[0].replace(/\/$/, '');
    return ({
      '/seller/dashboard': 'Tổng quan bán hàng',
      '/seller/pos': 'Bán hàng tại quầy',
      '/seller/orders': 'Quản lý đơn online',
      '/seller/customers': 'Khách hàng',
      '/seller/products': 'Sản phẩm và tồn kho',
      '/seller/order-support': 'Hỗ trợ đơn hàng'
    } as Record<string, string>)[path] ?? 'Khu vực bán hàng';
  }

  logout(): void {
    this.auth.logout();
    this.router.navigate(['/login']);
  }
}
