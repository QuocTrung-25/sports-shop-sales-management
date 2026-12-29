import { Component, inject } from '@angular/core';
import { DomSanitizer } from '@angular/platform-browser';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { environment } from '../../../environments/environment';
import { NavbarComponent } from '../../shared/components/navbar/navbar.component';

@Component({
  selector: 'app-store-info',
  standalone: true,
  imports: [NavbarComponent, RouterLink],
  templateUrl: './store-info.component.html',
  styleUrl: './store-info.component.scss'
})
export class StoreInfoComponent {
  readonly isContact = inject(ActivatedRoute).snapshot.data['section'] === 'contact';
  readonly contact = environment.storeContact;
  readonly mapsUrl = `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(this.contact.address)}`;
  readonly mapEmbedUrl = this.contact.mapEmbedUrl.startsWith('https://www.google.com/maps/embed?pb=')
    ? inject(DomSanitizer).bypassSecurityTrustResourceUrl(this.contact.mapEmbedUrl)
    : null;
}
