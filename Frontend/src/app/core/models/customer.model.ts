export interface Customer {
  id?: number;
  name: string;
  phone?: string;
  email?: string;
  address?: string;
  tier?: string;
  // Seller customer listings return this value scoped to the current seller's completed, paid orders.
  totalSpent?: number;
  userId?: number;
}
