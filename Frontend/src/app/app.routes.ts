import { Routes } from '@angular/router';

import { ProductListComponent } from './features/catalog/product-list/product-list.component';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'products' },
  { path: 'products', component: ProductListComponent },
  { path: '**', redirectTo: 'products' }
];
