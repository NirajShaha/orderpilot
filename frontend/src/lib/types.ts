export type Role = "CUSTOMER" | "ADMIN";

export interface User {
  id: string;
  email: string;
  fullName: string;
  role: Role;
  createdAt: string;
}

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresAt: string;
  user: User;
}

export interface Product {
  id: number;
  name: string;
  description: string;
  price: number;
  currency: string;
  imageKey: string | null;
  active: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface Stock {
  productId: number;
  availableQuantity: number;
  reservedQuantity: number;
  updatedAt: string | null;
}

export interface ImageUploadUrl {
  uploadUrl: string;
  objectKey: string;
  expiresInSeconds: number;
}

export interface ProductImageUrl {
  url: string;
  expiresInSeconds: number;
}

export type OrderStatus = "PENDING" | "INVENTORY_RESERVED" | "CONFIRMED" | "CANCELLED";

export interface OrderItem {
  id: number;
  productId: number;
  productName: string;
  unitPrice: number;
  quantity: number;
  lineTotal: number;
}

export interface Order {
  id: string;
  userId: string;
  status: OrderStatus;
  totalAmount: number;
  currency: string;
  createdAt: string;
  updatedAt: string;
  items: OrderItem[];
}

export interface InvoiceUrl {
  url: string;
  expiresInSeconds: number;
  objectKey: string;
}

export interface ChatResponse {
  reply: string;
}
