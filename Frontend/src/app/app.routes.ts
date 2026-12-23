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
  { path: 'seller/products', component: InventoryComponent, canActivate: [sellerGuard] },
  { path: 'seller/customers', component: CustomersComponent, canActivate: [sellerGuard] },
  { path: 'seller/pos', component: InventoryComponent, canActivate: [sellerGuard] },
  { path: '**', redirectTo: 'shop' }
];
