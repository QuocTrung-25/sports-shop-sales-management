import { Component, input } from '@angular/core';
import { ProductSizeGuide } from '../../../../core/models/product-size-guide.model';

@Component({
  selector: 'app-size-guide',
  standalone: true,
  templateUrl: './size-guide.component.html',
  styles: [`
    dialog {
      width: min(30rem, calc(100% - 2rem));
      max-height: calc(100% - 2rem);
      background: var(--bs-body-bg);
      color: var(--bs-body-color);
    }

    dialog::backdrop { background: rgb(0 0 0 / 40%); }
  `]
})
export class SizeGuideComponent {
  readonly guide = input.required<ProductSizeGuide>();
}
