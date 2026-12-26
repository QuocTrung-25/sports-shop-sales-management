import { Component, EventEmitter, Output } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';

import { PRODUCT_TYPES, SportProduct } from '../../../core/models/sport-product.model';

@Component({
  selector: 'app-product-form',
  standalone: true,
  imports: [ReactiveFormsModule],
  templateUrl: './product-form.component.html'
})
export class ProductFormComponent {

  @Output() readonly productCreated = new EventEmitter<SportProduct>();
  readonly types = PRODUCT_TYPES;

  readonly form = new FormGroup({
    name: new FormControl('', { nonNullable: true, validators: Validators.required }),
    type: new FormControl('', { nonNullable: true, validators: Validators.required }),
    sport: new FormControl('', { nonNullable: true, validators: Validators.required }),
    size: new FormControl('S,M,L', { nonNullable: true, validators: Validators.required }),
    brand: new FormControl('', { nonNullable: true, validators: Validators.required }),
    price: new FormControl(0, {
      nonNullable: true,
      validators: [Validators.required, Validators.min(1)]
    })
  });

  submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const value = this.form.getRawValue();
    const basePrice = value.price;
    const variants = value.size.split(',').map(size => ({
      sku: `SP-${Date.now()}-${size.trim()}`,
      sizeLabel: size.trim(),
      priceOverride: basePrice,
      stock: 10
    }));
    this.productCreated.emit({
      name: value.name,
      type: value.type,
      sport: value.sport,
      size: value.size,
      brand: value.brand,
      price: basePrice,
      basePrice,
      active: true,
      variants
    });
    this.form.reset({
      name: '',
      type: '',
      sport: '',
      size: '',
      brand: '',
      price: 0
    });
  }
}
