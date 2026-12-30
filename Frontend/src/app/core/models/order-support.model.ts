import { CustomerOrder } from './order.model';

export type SupportOrder = Pick<CustomerOrder, 'id' | 'orderCode'>;

export interface OrderConversation {
  orderId: SupportOrder['id'];
  orderCode: string;
  lastMessageAt: string;
}

export interface OrderMessage {
  id: number;
  fromStaff: boolean;
  content: string;
  createdAt: string;
}

export interface OrderSupportHistory {
  messages: OrderMessage[];
  cancelled: boolean;
}
