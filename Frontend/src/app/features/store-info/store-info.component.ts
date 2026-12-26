import { Component, inject } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { environment } from '../../../environments/environment';
import { NavbarComponent } from '../../shared/components/navbar/navbar.component';

@Component({
  selector: 'app-store-info',
  standalone: true,
  imports: [NavbarComponent, RouterLink],
  templateUrl: './store-info.component.html'
})
export class StoreInfoComponent {
  readonly isContact = inject(ActivatedRoute).snapshot.data['section'] === 'contact';
  readonly contact = environment.storeContact;
  readonly phoneNumber = this.contact.phone.replace(/[^+\d]/g, '');
}
