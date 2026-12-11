import { Component, EventEmitter, Output } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';

import { SportProduct } from '../../../core/models/sport-product.model';

@Component({
  selector: 'app-product-form',
  standalone: true,
  imports: [ReactiveFormsModule],
  templateUrl: './product-form.component.html'
})
export class ProductFormComponent {

  @Output() readonly productCreated = new EventEmitter<SportProduct>();

  readonly form = new FormGroup({
    name: new FormControl('', { nonNullable: true, validators: Validators.required }),
    type: new FormControl('', { nonNullable: true, validators: Validators.required }),
    sport: new FormControl('', { nonNullable: true, validators: Validators.required }),
    size: new FormControl('', { nonNullable: true, validators: Validators.required }),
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

    this.productCreated.emit(this.form.getRawValue());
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
