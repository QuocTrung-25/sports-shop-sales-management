import { Routes } from '@angular/router';

import { ProductListComponent } from './features/catalog/product-list/product-list.component';
import { LoginComponent } from './features/auth/login/login.component';
import { ShopComponent } from './features/shop/catalog/shop.component';
import { ProductDetailComponent } from './features/shop/product-detail/product-detail.component';
import { InventoryComponent } from './features/inventory/inventory.component';
import { CustomersComponent } from './features/customers/customers.component';
import { adminGuard } from './core/guards/admin.guard';
import { authGuard } from './core/guards/auth.guard';
import { buyerGuard } from './core/guards/buyer.guard';
import { sellerGuard } from './core/guards/seller.guard';
import { StoreLayoutComponent } from './shared/components/store-layout/store-layout.component';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'shop' },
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
  { path: 'admin/dashboard', component: ProductListComponent, canActivate: [adminGuard] },
  { path: 'admin/products', component: ProductListComponent, canActivate: [adminGuard] },
  { path: 'admin/products/new', component: ProductListComponent, canActivate: [adminGuard] },
  { path: 'admin/products/edit/:id', component: ProductListComponent, canActivate: [adminGuard] },
  { path: 'admin/users', canActivate: [adminGuard], loadComponent: () => import('./features/auth/admin-users/admin-users.component').then(m => m.AdminUsersComponent) },
  { path: 'seller/products', component: InventoryComponent, canActivate: [sellerGuard] },
  { path: 'seller/customers', component: CustomersComponent, canActivate: [sellerGuard] },
  { path: 'seller/pos', component: InventoryComponent, canActivate: [sellerGuard] },
  { path: 'seller/orders', canActivate: [sellerGuard],
    loadComponent: () => import('./features/seller/online-orders/online-orders.component').then(m => m.SellerOnlineOrdersComponent) },
  { path: 'seller/order-support', canActivate: [sellerGuard], loadComponent: () => import('./features/seller/order-support/seller-support.component').then(m => m.SellerSupportComponent) },
  { path: '**', redirectTo: 'shop' }
];
