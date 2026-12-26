import { Component } from '@angular/core';
import { Router, RouterLink, RouterLinkActive } from '@angular/router';
import { AuthService } from '../../../core/services/auth.service';

@Component({
  selector: 'app-navbar',
  standalone: true,
  imports: [RouterLink, RouterLinkActive],
  templateUrl: './navbar.component.html'
})
export class NavbarComponent {
  constructor(public readonly auth: AuthService, private readonly router: Router) {}

  get pageLabel(): string {
    switch (this.router.url.split(/[?#]/)[0]) {
      case '/admin/dashboard': return 'Tổng quan';
      case '/admin/products': return 'Sản phẩm';
      case '/admin/inventory': return 'Tồn kho';
      case '/admin/imports': return 'Nhập kho';
      case '/admin/users': return 'Nhân viên';
      case '/admin/reports': return 'Báo cáo';
      case '/admin/orders': return 'Đơn hàng';
      case '/seller/dashboard': return 'Tổng quan bán hàng';
      case '/seller/pos': return 'Bán hàng tại quầy';
      case '/seller/orders': return 'Đơn online';
      case '/seller/products': return 'Tra cứu tồn kho';
      case '/seller/customers': return 'Khách hàng';
      default: return 'Tổng quan';
    }
  }

  logout(): void {
    this.auth.logout();
    this.router.navigate(['/login']);
  }
}
