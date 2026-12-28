"use client";
/* eslint-disable react-hooks/set-state-in-effect -- cart is hydrated from localStorage after mount */

import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from "react";
import type { Product } from "@/lib/types";

export interface CartItem {
  productId: number;
  name: string;
  price: number;
  currency: string;
  quantity: number;
  imageKey: string | null;
}

interface AddResult {
  ok: boolean;
  message?: string;
}

interface CartContextValue {
  items: CartItem[];
  ready: boolean;
  count: number;
  total: number;
  currency: string | null;
  addItem: (product: Product, quantity?: number) => AddResult;
  setQuantity: (productId: number, quantity: number) => void;
  removeItem: (productId: number) => void;
  clearCart: () => void;
}

const CART_KEY = "orderpilot.cart";
const MAX_QUANTITY = 1000;

const CartContext = createContext<CartContextValue | null>(null);

export function CartProvider({ children }: { children: ReactNode }) {
  const [items, setItems] = useState<CartItem[]>([]);
  const [ready, setReady] = useState(false);

  useEffect(() => {
    try {
      const raw = window.localStorage.getItem(CART_KEY);
      if (raw) {
        const parsed: unknown = JSON.parse(raw);
        if (Array.isArray(parsed)) {
          setItems(
            parsed.filter(
              (item): item is CartItem =>
                !!item &&
                typeof item === "object" &&
                typeof (item as CartItem).productId === "number" &&
                typeof (item as CartItem).quantity === "number",
            ),
          );
        }
      }
    } catch {
      // Ignore malformed cart storage.
    }
    setReady(true);
  }, []);

  useEffect(() => {
    if (!ready) {
      return;
    }
    try {
      window.localStorage.setItem(CART_KEY, JSON.stringify(items));
    } catch {
      // Ignore storage failures.
    }
  }, [items, ready]);

  const addItem = useCallback(
    (product: Product, quantity = 1): AddResult => {
      const existingCurrency = items[0]?.currency;
      if (existingCurrency && existingCurrency !== product.currency) {
        return {
          ok: false,
          message: `Your cart already has items in ${existingCurrency}. An order can only use one currency.`,
        };
      }
      const existing = items.find((item) => item.productId === product.id);
      const nextQuantity = (existing?.quantity ?? 0) + quantity;
      if (nextQuantity > MAX_QUANTITY) {
        return { ok: false, message: `You can order at most ${MAX_QUANTITY} units of one product.` };
      }
      if (existing) {
        setItems((current) =>
          current.map((item) =>
            item.productId === product.id ? { ...item, quantity: nextQuantity } : item,
          ),
        );
      } else {
        setItems((current) => [
          ...current,
          {
            productId: product.id,
            name: product.name,
            price: product.price,
            currency: product.currency,
            quantity,
            imageKey: product.imageKey,
          },
        ]);
      }
      return { ok: true };
    },
    [items],
  );

  const setQuantity = useCallback((productId: number, quantity: number) => {
    const clamped = Math.max(1, Math.min(MAX_QUANTITY, Math.floor(quantity)));
    setItems((current) =>
      current.map((item) => (item.productId === productId ? { ...item, quantity: clamped } : item)),
    );
  }, []);

  const removeItem = useCallback((productId: number) => {
    setItems((current) => current.filter((item) => item.productId !== productId));
  }, []);

  const clearCart = useCallback(() => {
    setItems([]);
  }, []);

  const value = useMemo<CartContextValue>(() => {
    const count = items.reduce((sum, item) => sum + item.quantity, 0);
    const total = items.reduce((sum, item) => sum + item.price * item.quantity, 0);
    return {
      items,
      ready,
      count,
      total,
      currency: items[0]?.currency ?? null,
      addItem,
      setQuantity,
      removeItem,
      clearCart,
    };
  }, [items, ready, addItem, setQuantity, removeItem, clearCart]);

  return <CartContext.Provider value={value}>{children}</CartContext.Provider>;
}

export function useCart(): CartContextValue {
  const context = useContext(CartContext);
  if (!context) {
    throw new Error("useCart must be used inside CartProvider");
  }
  return context;
}
