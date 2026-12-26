import { Component, inject } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { environment } from '../../../environments/environment';

@Component({
  selector: 'app-store-info',
  standalone: true,
  imports: [RouterLink],
  templateUrl: './store-info.component.html'
})
export class StoreInfoComponent {
  readonly isContact = inject(ActivatedRoute).snapshot.data['section'] === 'contact';
  readonly contact = environment.storeContact;
  readonly phoneNumber = this.contact.phone.replace(/[^+\d]/g, '');
}
