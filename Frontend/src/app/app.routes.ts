import { Routes } from '@angular/router';

import { ProductListComponent } from './features/catalog/product-list/product-list.component';
import { LoginComponent } from './features/auth/login/login.component';
import { ShopComponent } from './features/shop/catalog/shop.component';
import { ProductDetailComponent } from './features/shop/product-detail/product-detail.component';
import { InventoryComponent } from './features/inventory/inventory.component';
import { CustomersComponent } from './features/customers/customers.component';
import { AdminUsersComponent } from './features/admin/admin-users.component';
import { InventoryImportComponent } from './features/inventory/inventory-import.component';
import { AdminReportComponent } from './features/admin/admin-report.component';
import { AdminOrdersComponent } from './features/admin/admin-orders.component';
import { DashboardComponent } from './features/dashboard/dashboard.component';
import { OrderHistoryComponent } from './features/pos/order-history/order-history.component';
import { SellerDashboardComponent } from './features/dashboard/seller-dashboard.component';
import { CartCheckoutComponent } from './features/pos/cart-checkout/cart-checkout.component';
import { SellerLayoutComponent } from './features/seller/seller-layout.component';
import { SellerProductsComponent } from './features/seller/seller-products.component';
import { authGuard } from './core/guards/auth.guard';
import { buyerGuard } from './core/guards/buyer.guard';
import { adminGuard } from './core/guards/admin.guard';
import { sellerGuard } from './core/guards/seller.guard';
import { customerShopGuard } from './core/guards/customer-shop.guard';
import { inject } from '@angular/core';
import { AuthService } from './core/services/auth.service';

export const routes: Routes = [
  {
    path: '',
    pathMatch: 'full',
    redirectTo: () => {
      const role = inject(AuthService).getRole();
      if (role === 'ROLE_ADMIN') return '/admin/dashboard';
      if (role === 'ROLE_SELLER') return '/seller/pos';
      return '/shop';
    }
  },
  { path: 'login', component: LoginComponent },
  { path: 'register', loadComponent: () => import('./features/auth/register/register.component').then(m => m.RegisterComponent) },
  { path: 'shop', component: ShopComponent, canActivate: [customerShopGuard] },
  { path: 'shop/products', component: ShopComponent, canActivate: [customerShopGuard], data: { catalogOnly: true } },
  { path: 'shop/cart', canActivate: [buyerGuard], loadComponent: () => import('./features/shop/cart/cart.component').then(m => m.CartComponent) },
  { path: 'account/profile', canActivate: [authGuard], loadComponent: () => import('./features/auth/profile/profile.component').then(m => m.ProfileComponent) },
  { path: 'account/password', canActivate: [authGuard], loadComponent: () => import('./features/auth/change-password/change-password.component').then(m => m.ChangePasswordComponent) },
  { path: 'contact', data: { section: 'contact' }, loadComponent: () => import('./features/store-info/store-info.component').then(m => m.StoreInfoComponent) },
  { path: 'about', data: { section: 'about' }, loadComponent: () => import('./features/store-info/store-info.component').then(m => m.StoreInfoComponent) },
  { path: 'shop/product/:id', component: ProductDetailComponent, canActivate: [customerShopGuard] },
  { path: 'admin/dashboard', component: DashboardComponent, canActivate: [adminGuard] },
  { path: 'admin/products', component: ProductListComponent, canActivate: [adminGuard] },
  { path: 'admin/products/new', component: ProductListComponent, canActivate: [adminGuard] },
  { path: 'admin/products/edit/:id', component: ProductListComponent, canActivate: [adminGuard] },
  { path: 'admin/inventory', component: InventoryComponent, canActivate: [adminGuard] },
  { path: 'admin/imports', component: InventoryImportComponent, canActivate: [adminGuard] },
  { path: 'admin/users', component: AdminUsersComponent, canActivate: [adminGuard] },
  { path: 'admin/reports', component: AdminReportComponent, canActivate: [adminGuard] },
  { path: 'admin/orders', component: AdminOrdersComponent, canActivate: [adminGuard] },
  {
    path: 'seller',
    component: SellerLayoutComponent,
    canActivate: [sellerGuard],
    canActivateChild: [sellerGuard],
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'dashboard' },
      { path: 'dashboard', component: SellerDashboardComponent },
      { path: 'products', component: SellerProductsComponent },
      { path: 'customers', component: CustomersComponent },
      { path: 'pos', component: CartCheckoutComponent },
      { path: 'orders', component: OrderHistoryComponent }
    ]
  },
  { path: '**', redirectTo: 'shop' }
];
