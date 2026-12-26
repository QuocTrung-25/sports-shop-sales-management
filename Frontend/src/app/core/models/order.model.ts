export type OrderPaymentMethod = 'COD' | 'TRANSFER';

export interface OnlineOrderRequest {
  requestId: string;
  recipientName: string;
  recipientPhone: string;
  shippingAddress: string;
  note: string;
  paymentMethod: OrderPaymentMethod;
  items: { variantId: string; quantity: number }[];
}

export interface Order {
  id: string;
  orderCode: string;
  channel: 'ONLINE';
  status: 'PENDING' | 'CONFIRMED' | 'COMPLETED' | 'CANCELLED';
  totalAmount: number;
  paymentMethod: OrderPaymentMethod;
}
