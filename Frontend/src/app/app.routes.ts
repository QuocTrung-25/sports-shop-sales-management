import { Routes } from '@angular/router';

import { ProductListComponent } from './features/catalog/product-list/product-list.component';
import { LoginComponent } from './features/auth/login/login.component';
import { ShopComponent } from './features/shop/shop.component';
import { ProductDetailComponent } from './features/shop/product-detail.component';
import { InventoryComponent } from './features/inventory/inventory.component';
import { CustomersComponent } from './features/customers/customers.component';
import { AdminUsersComponent } from './features/admin/admin-users.component';
import { InventoryImportComponent } from './features/inventory/inventory-import.component';
import { AdminReportComponent } from './features/admin/admin-report.component';
import { DashboardComponent } from './features/dashboard/dashboard.component';
import { OrderHistoryComponent } from './features/pos/order-history/order-history.component';
import { SellerDashboardComponent } from './features/dashboard/seller-dashboard.component';
import { CartCheckoutComponent } from './features/pos/cart-checkout/cart-checkout.component';
import { SellerLayoutComponent } from './features/seller/seller-layout.component';
import { SellerProductsComponent } from './features/seller/seller-products.component';
import { adminGuard } from './core/guards/admin.guard';
import { sellerGuard } from './core/guards/seller.guard';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'shop' },
  { path: 'login', component: LoginComponent },
  { path: 'register', loadComponent: () => import('./features/auth/register/register.component').then(m => m.RegisterComponent) },
  { path: 'shop', component: ShopComponent },
  { path: 'shop/product/:id', component: ProductDetailComponent },
  { path: 'admin/dashboard', component: DashboardComponent, canActivate: [adminGuard] },
  { path: 'admin/products', component: ProductListComponent, canActivate: [adminGuard] },
  { path: 'admin/products/new', component: ProductListComponent, canActivate: [adminGuard] },
  { path: 'admin/products/edit/:id', component: ProductListComponent, canActivate: [adminGuard] },
  { path: 'admin/inventory', component: InventoryComponent, canActivate: [adminGuard] },
  { path: 'admin/imports', component: InventoryImportComponent, canActivate: [adminGuard] },
  { path: 'admin/users', component: AdminUsersComponent, canActivate: [adminGuard] },
  { path: 'admin/reports', component: AdminReportComponent, canActivate: [adminGuard] },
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
      { path: 'orders', component: OrderHistoryComponent },
      { path: 'order-support', loadComponent: () => import('./features/seller/order-support/seller-support.component').then(m => m.SellerSupportComponent) }
    ]
  },
  { path: '**', redirectTo: 'shop' }
];
