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
  error = '';
  constructor(public readonly auth: AuthService, private readonly router: Router) {}

  get pageTitle(): string {
    const path = this.router.url.split(/[?#]/)[0].replace(/\/$/, '');
    return ({
      '/seller/dashboard': 'Tổng quan bán hàng',
      '/seller/pos': 'Bán hàng tại quầy',
      '/seller/orders': 'Quản lý đơn online',
      '/seller/sales-history': 'Lịch sử bán hàng',
      '/seller/order-support': 'Hỗ trợ đơn hàng',
      '/seller/customers': 'Khách hàng',
      '/seller/products': 'Sản phẩm'
    } as Record<string, string>)[path] ?? 'Khu vực bán hàng';
  }

  logout(): void {
    this.auth.logout().subscribe({
      next: () => this.router.navigate(['/login']),
      error: () => { this.error = 'Không thể đăng xuất. Vui lòng thử lại.'; }
    });
  }
}
