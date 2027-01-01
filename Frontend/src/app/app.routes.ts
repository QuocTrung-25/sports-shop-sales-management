import { Routes } from '@angular/router';

import { ProductListComponent } from './features/catalog/product-list/product-list.component';
import { LoginComponent } from './features/auth/login/login.component';
import { ShopComponent } from './features/shop/catalog/shop.component';
import { ProductDetailComponent } from './features/shop/product-detail/product-detail.component';
import { CustomersComponent } from './features/customers/customers.component';
import { AdminUsersComponent } from './features/admin/admin-users.component';
import { AdminReportComponent } from './features/admin/admin-report.component';
import { AdminOrdersComponent } from './features/admin/admin-orders.component';
import { AdminUnassignedOrdersComponent } from './features/admin/admin-unassigned-orders.component';
import { DashboardComponent } from './features/dashboard/dashboard.component';
import { OrderHistoryComponent } from './features/pos/order-history/order-history.component';
import { SellerDashboardComponent } from './features/dashboard/seller-dashboard.component';
import { CartCheckoutComponent } from './features/pos/cart-checkout/cart-checkout.component';
import { SellerLayoutComponent } from './features/seller/seller-layout.component';
import { SellerProductsComponent } from './features/seller/seller-products.component';
import { SellerSalesHistoryComponent } from './features/seller/sales-history/seller-sales-history.component';
import { InventoryComponent } from './features/inventory/inventory.component';
import { InventoryImportComponent } from './features/inventory/inventory-import.component';
import { AdminSuppliersComponent } from './features/inventory/admin-suppliers.component';
import { authGuard } from './core/guards/auth.guard';
import { buyerGuard } from './core/guards/buyer.guard';
import { adminGuard } from './core/guards/admin.guard';
import { sellerGuard } from './core/guards/seller.guard';
import { inject } from '@angular/core';
import { AuthService } from './core/services/auth.service';

import { StoreLayoutComponent } from './shared/components/store-layout/store-layout.component';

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
  {
    path: '', component: StoreLayoutComponent, children: [
      { path: 'login', component: LoginComponent },
      { path: 'register', loadComponent: () => import('./features/auth/register/register.component').then(m => m.RegisterComponent) },
      { path: 'account/orders', canActivate: [buyerGuard], loadComponent: () => import('./features/shop/orders/orders.component').then(m => m.OrdersComponent) },
      { path: 'account/profile', canActivate: [authGuard], loadComponent: () => import('./features/auth/profile/profile.component').then(m => m.ProfileComponent) },
      { path: 'account/password', canActivate: [authGuard], loadComponent: () => import('./features/auth/change-password/change-password.component').then(m => m.ChangePasswordComponent) },
      { path: 'shop', loadComponent: () => import('./features/shop/home/home.component').then(m => m.HomeComponent) },
      { path: 'shop/products', component: ShopComponent },
      { path: 'shop/cart', canActivate: [buyerGuard], loadComponent: () => import('./features/shop/cart/cart.component').then(m => m.CartComponent) },
      { path: 'shop/favorites', canActivate: [buyerGuard], loadComponent: () => import('./features/shop/favorites/favorites.component').then(m => m.FavoritesComponent) },
      { path: 'shop/product/:id', component: ProductDetailComponent },
      { path: 'contact', data: { section: 'contact' }, loadComponent: () => import('./features/store-info/store-info.component').then(m => m.StoreInfoComponent) },
      { path: 'about', data: { section: 'about' }, loadComponent: () => import('./features/store-info/store-info.component').then(m => m.StoreInfoComponent) }
    ]
  },
  { path: 'admin/dashboard', component: DashboardComponent, canActivate: [adminGuard] },
  { path: 'admin/products', component: ProductListComponent, canActivate: [adminGuard] },
  { path: 'admin/products/edit/:id', component: ProductListComponent, canActivate: [adminGuard] },
  { path: 'admin/users', component: AdminUsersComponent, canActivate: [adminGuard] },
  { path: 'admin/reports', component: AdminReportComponent, canActivate: [adminGuard] },
  { path: 'admin/orders', component: AdminOrdersComponent, canActivate: [adminGuard] },
  { path: 'admin/unassigned-orders', component: AdminUnassignedOrdersComponent, canActivate: [adminGuard] },
  { path: 'admin/messages', canActivate: [adminGuard], loadComponent: () => import('./features/seller/order-support/seller-support.component').then(m => m.SellerSupportComponent) },
  { path: 'admin/inventory', component: InventoryComponent, canActivate: [adminGuard] },
  { path: 'admin/imports', component: InventoryImportComponent, canActivate: [adminGuard] },
  { path: 'admin/suppliers', component: AdminSuppliersComponent, canActivate: [adminGuard] },
  {
    path: 'seller',
    component: SellerLayoutComponent,
    canActivate: [sellerGuard],
    canActivateChild: [sellerGuard],
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'dashboard' },
      { path: 'dashboard', component: SellerDashboardComponent },
      { path: 'products', component: SellerProductsComponent },
      { path: 'sales-history', component: SellerSalesHistoryComponent },
      { path: 'customers', component: CustomersComponent },
      { path: 'pos', component: CartCheckoutComponent },
      { path: 'orders', component: OrderHistoryComponent },
      { path: 'order-support', loadComponent: () => import('./features/seller/order-support/seller-support.component').then(m => m.SellerSupportComponent) }
    ]
  },
  { path: '**', redirectTo: 'shop' }
];
