"use client";

import { useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import {
  AlertCircle,
  Info,
  Loader2,
  LogIn,
  Minus,
  Plus,
  ShoppingCart,
  Trash2,
} from "lucide-react";
import { toast } from "sonner";
import { ProductImage } from "@/components/product-image";
import { Button, buttonVariants } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { apiPost, errorMessage } from "@/lib/api";
import { useAuth } from "@/lib/auth-context";
import { useCart } from "@/lib/cart-context";
import type { Order } from "@/lib/types";
import { formatMoney } from "@/lib/utils";

export default function CartPage() {
  const router = useRouter();
  const { items, ready, count, total, currency, setQuantity, removeItem, clearCart } = useCart();
  const { user, token, ready: authReady } = useAuth();
  const [placing, setPlacing] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function placeOrder() {
    if (!token || !user || items.length === 0 || placing) {
      return;
    }
    setPlacing(true);
    setError(null);
    try {
      const order = await apiPost<Order>(
        "/orders",
        { items: items.map((item) => ({ productId: item.productId, quantity: item.quantity })) },
        { token },
      );
      clearCart();
      toast.success("Order placed — processing now");
      router.push(`/orders/${order.id}`);
    } catch (err) {
      const message = errorMessage(err);
      setError(message);
      toast.error(message);
    } finally {
      setPlacing(false);
    }
  }

  if (!ready) {
    return (
      <div className="flex flex-1 items-center justify-center py-24">
        <Loader2 className="h-6 w-6 animate-spin text-indigo-500" />
      </div>
    );
  }

  return (
    <div className="mx-auto w-full max-w-6xl px-4 py-8 sm:px-6 lg:px-8">
      <div className="flex items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold tracking-tight text-slate-900">Your cart</h1>
          <p className="mt-1 text-sm text-slate-500">
            {count > 0
              ? `${count} item${count === 1 ? "" : "s"} ready to order`
              : "Nothing here yet."}
          </p>
        </div>
        {items.length > 0 ? (
          <Button variant="ghost" size="sm" onClick={clearCart}>
            <Trash2 className="h-4 w-4" /> Clear cart
          </Button>
        ) : null}
      </div>

      {items.length === 0 ? (
        <Card className="mt-6 flex flex-col items-center gap-3 border-dashed px-6 py-16 text-center">
          <span className="flex h-12 w-12 items-center justify-center rounded-full bg-slate-100 text-slate-500">
            <ShoppingCart className="h-6 w-6" />
          </span>
          <div>
            <h2 className="font-semibold text-slate-900">Your cart is empty</h2>
            <p className="mt-1 max-w-sm text-sm text-slate-500">
              Browse the catalog, pick something you like and it will show up here.
            </p>
          </div>
          <Link href="/" className={buttonVariants({ className: "mt-2" })}>
            Browse products
          </Link>
        </Card>
      ) : (
        <div className="mt-6 grid items-start gap-6 lg:grid-cols-[1fr_360px]">
          <Card className="divide-y divide-slate-100 overflow-hidden">
            {items.map((item) => (
              <div key={item.productId} className="flex gap-4 p-4 sm:p-5">
                <ProductImage
                  productId={item.productId}
                  imageKey={item.imageKey}
                  alt={item.name}
                  className="h-20 w-20 shrink-0 rounded-xl sm:h-24 sm:w-24"
                />
                <div className="flex min-w-0 flex-1 flex-col justify-between gap-3">
                  <div className="flex items-start justify-between gap-3">
                    <div className="min-w-0">
                      <p className="truncate font-semibold text-slate-900">{item.name}</p>
                      <p className="mt-0.5 text-xs text-slate-500">
                        {formatMoney(item.price, item.currency)} each
                      </p>
                    </div>
                    <button
                      type="button"
                      onClick={() => removeItem(item.productId)}
                      aria-label={`Remove ${item.name}`}
                      className="flex h-8 w-8 shrink-0 cursor-pointer items-center justify-center rounded-lg text-slate-400 transition-colors hover:bg-rose-50 hover:text-rose-600"
                    >
                      <Trash2 className="h-4 w-4" />
                    </button>
                  </div>
                  <div className="flex flex-wrap items-center justify-between gap-3">
                    <div className="inline-flex items-center rounded-lg border border-slate-200 bg-white">
                      <button
                        type="button"
                        onClick={() => setQuantity(item.productId, item.quantity - 1)}
                        disabled={item.quantity <= 1}
                        aria-label="Decrease quantity"
                        className="flex h-8 w-8 cursor-pointer items-center justify-center rounded-l-lg text-slate-500 transition-colors hover:bg-slate-50 hover:text-slate-900 disabled:cursor-not-allowed disabled:opacity-40"
                      >
                        <Minus className="h-3.5 w-3.5" />
                      </button>
                      <span className="w-9 text-center text-sm font-medium text-slate-900">
                        {item.quantity}
                      </span>
                      <button
                        type="button"
                        onClick={() => setQuantity(item.productId, item.quantity + 1)}
                        disabled={item.quantity >= 1000}
                        aria-label="Increase quantity"
                        className="flex h-8 w-8 cursor-pointer items-center justify-center rounded-r-lg text-slate-500 transition-colors hover:bg-slate-50 hover:text-slate-900 disabled:cursor-not-allowed disabled:opacity-40"
                      >
                        <Plus className="h-3.5 w-3.5" />
                      </button>
                    </div>
                    <span className="font-semibold text-slate-900">
                      {formatMoney(item.price * item.quantity, item.currency)}
                    </span>
                  </div>
                </div>
              </div>
            ))}
          </Card>

          <Card className="p-5 lg:sticky lg:top-24">
            <h2 className="text-base font-semibold text-slate-900">Order summary</h2>
            <dl className="mt-4 space-y-2 text-sm">
              <div className="flex items-center justify-between text-slate-600">
                <dt>
                  Subtotal ({count} item{count === 1 ? "" : "s"})
                </dt>
                <dd>{formatMoney(total, currency ?? "INR")}</dd>
              </div>
              <div className="flex items-center justify-between text-slate-600">
                <dt>Shipping</dt>
                <dd className="font-medium text-emerald-600">Free</dd>
              </div>
              <div className="flex items-center justify-between border-t border-slate-100 pt-3 text-base font-semibold text-slate-900">
                <dt>Total</dt>
                <dd>{formatMoney(total, currency ?? "INR")}</dd>
              </div>
            </dl>

            <div className="mt-4 flex gap-2 rounded-xl bg-indigo-50/70 p-3 text-xs leading-relaxed text-indigo-900">
              <Info className="mt-0.5 h-3.5 w-3.5 shrink-0" />
              <p>
                Placing an order starts an asynchronous saga: stock is reserved, payment is
                captured and your order is confirmed in a few seconds.
              </p>
            </div>

            {error ? (
              <div
                role="alert"
                className="mt-4 flex items-start gap-2 rounded-xl border border-rose-200 bg-rose-50 px-3 py-2.5 text-xs text-rose-700"
              >
                <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
                <span>{error}</span>
              </div>
            ) : null}

            <div className="mt-5">
              {!authReady ? (
                <Skeleton className="h-11 w-full rounded-xl" />
              ) : user ? (
                <Button
                  className="h-11 w-full"
                  size="lg"
                  onClick={() => void placeOrder()}
                  disabled={placing}
                >
                  {placing ? (
                    <>
                      <Loader2 className="h-4 w-4 animate-spin" /> Placing order…
                    </>
                  ) : (
                    <>
                      Place order <ShoppingCart className="h-4 w-4" />
                    </>
                  )}
                </Button>
              ) : (
                <Link
                  href="/login?next=%2Fcart"
                  className={buttonVariants({ size: "lg", className: "w-full" })}
                >
                  <LogIn className="h-4 w-4" /> Sign in to place order
                </Link>
              )}
            </div>
            <p className="mt-3 text-center text-xs text-slate-400">
              You will see live order progress on the next screen.
            </p>
          </Card>
        </div>
      )}
    </div>
  );
}
