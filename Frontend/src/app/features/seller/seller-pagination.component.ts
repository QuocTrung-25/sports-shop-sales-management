import { Component, computed, input, output } from '@angular/core';

@Component({
  selector: 'app-seller-pagination',
  standalone: true,
  templateUrl: './seller-pagination.component.html'
})
export class SellerPaginationComponent {
  readonly page = input.required<number>();
  readonly pageCount = input.required<number>();
  readonly totalElements = input.required<number>();
  readonly size = input.required<number>();
  readonly pageChange = output<number>();
  readonly sizeChange = output<number>();
  readonly pages = computed(() => {
    const count = this.pageCount();
    const length = Math.min(count, 5);
    const first = Math.max(1, Math.min(this.page() - Math.floor(length / 2), count - length + 1));
    return Array.from({ length }, (_, index) => first + index);
  });
}
