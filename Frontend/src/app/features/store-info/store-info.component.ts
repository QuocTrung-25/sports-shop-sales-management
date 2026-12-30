import { Component, inject } from '@angular/core';
import { DomSanitizer } from '@angular/platform-browser';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { environment } from '../../../environments/environment';
import { AuthService } from '../../core/services/auth.service';
import { BuyerContactsComponent } from '../shop/buyer-contacts/buyer-contacts.component';

@Component({
  selector: 'app-store-info',
  standalone: true,
  imports: [BuyerContactsComponent, RouterLink],
  templateUrl: './store-info.component.html',
  styleUrl: './store-info.component.scss'
})
export class StoreInfoComponent {
  readonly isContact = inject(ActivatedRoute).snapshot.data['section'] === 'contact';
  readonly isBuyer = inject(AuthService).getRole() === 'ROLE_CUSTOMER';
  readonly contact = environment.storeContact;
  readonly mapsUrl = `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(this.contact.address)}`;
  readonly mapEmbedUrl = this.contact.mapEmbedUrl.startsWith('https://www.google.com/maps/embed?pb=')
    ? inject(DomSanitizer).bypassSecurityTrustResourceUrl(this.contact.mapEmbedUrl)
    : null;
}
