import { Component, OnInit, signal } from '@angular/core';
import { CurrencyPipe } from '@angular/common';
import { ProductVariant } from '../../core/models/sport-product.model';
import { InventoryService } from '../../core/services/inventory.service';
import { NavbarComponent } from '../../shared/components/navbar/navbar.component';

@Component({
  selector: 'app-inventory',
  standalone: true,
  imports: [CurrencyPipe, NavbarComponent],
  templateUrl: './inventory.component.html'
})
export class InventoryComponent implements OnInit {
  readonly variants = signal<ProductVariant[]>([]);
  constructor(private readonly inventory: InventoryService) {}
  ngOnInit(): void {
    this.inventory.getInventory().subscribe(items => this.variants.set(items));
  }
}
