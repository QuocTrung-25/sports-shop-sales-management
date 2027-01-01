import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { FooterComponent } from '../footer/footer.component';

@Component({
  selector: 'app-store-layout',
  standalone: true,
  imports: [RouterOutlet, FooterComponent],
  template: `
    <div class="d-flex flex-column min-vh-100">
      <div class="flex-grow-1">
        <router-outlet />
      </div>
      <app-footer />
    </div>
  `
})
export class StoreLayoutComponent {}
