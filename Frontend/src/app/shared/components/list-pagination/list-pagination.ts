import { computed, signal, type Signal } from '@angular/core';

export function paginateList<T>(items: Signal<readonly T[]>, pageSize: number) {
  const selectedPage = signal(1);
  const pageCount = computed(() => Math.ceil(items().length / pageSize));
  const currentPage = computed(() => Math.min(selectedPage(), Math.max(1, pageCount())));
  const visibleItems = computed(() => {
    const start = (currentPage() - 1) * pageSize;
    return items().slice(start, start + pageSize);
  });

  return {
    pageCount,
    currentPage,
    visibleItems,
    reset(): void {
      selectedPage.set(1);
    },
    goToPage(page: number): boolean {
      if (page < 1 || page > pageCount() || page === currentPage()) return false;
      selectedPage.set(page);
      return true;
    }
  };
}
