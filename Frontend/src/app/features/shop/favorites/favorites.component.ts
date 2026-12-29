import { CurrencyPipe } from '@angular/common';
import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { FavoritesService } from '../../../core/services/favorites.service';
import { NavbarComponent } from '../../../shared/components/navbar/navbar.component';

@Component({
  selector: 'app-favorites',
  standalone: true,
  imports: [CurrencyPipe, RouterLink, NavbarComponent],
  templateUrl: './favorites.component.html'
})
export class FavoritesComponent {
  readonly favorites = inject(FavoritesService);
}
