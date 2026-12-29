import { Component, computed, input, output } from '@angular/core';

const MAX_PAGE_BUTTONS = 5;

@Component({
  selector: 'app-list-pagination',
  standalone: true,
  templateUrl: './list-pagination.component.html'
})
export class ListPaginationComponent {
  readonly label = input.required<string>();
  readonly page = input.required<number>();
  readonly pageCount = input.required<number>();
  readonly pageChange = output<number>();
  readonly pages = computed(() => {
    const count = this.pageCount();
    const length = Math.min(count, MAX_PAGE_BUTTONS);
    const centeredStart = this.page() - Math.floor(length / 2);
    const first = Math.max(1, Math.min(centeredStart, count - length + 1));
    return Array.from({ length }, (_, index) => first + index);
  });
}
