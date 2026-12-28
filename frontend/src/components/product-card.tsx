"use client";

import { useEffect, useState } from "react";
import { Loader2, ShoppingCart } from "lucide-react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { ProductImage } from "@/components/product-image";
import { apiGet } from "@/lib/api";
import { useCart } from "@/lib/cart-context";
import type { Product, Stock } from "@/lib/types";
import { cn, formatMoney } from "@/lib/utils";

export function ProductCard({ product }: { product: Product }) {
  const { addItem, items } = useCart();
  const [stock, setStock] = useState<Stock | null>(null);
  const [stockState, setStockState] = useState<"loading" | "ready" | "error">("loading");

  useEffect(() => {
    let cancelled = false;
    apiGet<Stock>(`/inventory/stock/${product.id}`)
      .then((data) => {
        if (!cancelled) {
          setStock(data);
          setStockState("ready");
        }
      })
      .catch(() => {
        if (!cancelled) {
          setStockState("error");
        }
      });
    return () => {
      cancelled = true;
    };
  }, [product.id]);

  const available = stockState === "ready" && stock ? stock.availableQuantity : null;
  const outOfStock = available === 0;
  const canAdd = available !== null && available > 0;
  const inCart = items.find((item) => item.productId === product.id)?.quantity ?? 0;

  const handleAdd = () => {
    const result = addItem(product);
    if (result.ok) {
      toast.success(`${product.name} added to cart`);
    } else {
      toast.error(result.message ?? "Could not add this product to your cart.");
    }
  };

  return (
    <div className="group flex flex-col overflow-hidden rounded-2xl border border-slate-200/80 bg-white shadow-sm shadow-slate-900/[0.03] transition duration-200 hover:-translate-y-0.5 hover:border-indigo-200 hover:shadow-lg hover:shadow-indigo-900/[0.06]">
      <ProductImage
        productId={product.id}
        imageKey={product.imageKey}
        alt={product.name}
        className="aspect-[4/3] w-full"
      />
      <div className="flex flex-1 flex-col gap-2.5 p-4">
        <div className="flex items-start justify-between gap-3">
          <h3 className="font-semibold leading-snug text-slate-900">{product.name}</h3>
          <span className="shrink-0 font-semibold text-slate-900">
            {formatMoney(product.price, product.currency)}
          </span>
        </div>
        <p className="line-clamp-2 text-sm leading-relaxed text-slate-500">{product.description}</p>

        <div className="mt-auto flex items-center justify-between gap-2 pt-2">
          {stockState === "loading" ? (
            <Skeleton className="h-5 w-24 rounded-full" />
          ) : stockState === "error" ? (
            <span className="inline-flex items-center gap-1.5 text-xs font-medium text-slate-400">
              Stock unavailable
            </span>
          ) : (
            <span
              className={cn(
                "inline-flex items-center gap-1.5 text-xs font-medium",
                outOfStock
                  ? "text-rose-600"
                  : available !== null && available <= 5
                    ? "text-amber-600"
                    : "text-emerald-600",
              )}
              title={
                stock
                  ? `${stock.availableQuantity} available, ${stock.reservedQuantity} reserved`
                  : undefined
              }
            >
              <span
                className={cn(
                  "h-1.5 w-1.5 rounded-full",
                  outOfStock
                    ? "bg-rose-500"
                    : available !== null && available <= 5
                      ? "bg-amber-500"
                      : "bg-emerald-500",
                )}
              />
              {outOfStock
                ? "Out of stock"
                : available !== null && available <= 5
                  ? `Only ${available} left`
                  : `${available} in stock`}
            </span>
          )}
          {inCart > 0 ? (
            <span className="text-xs font-medium text-indigo-600">In cart: {inCart}</span>
          ) : null}
        </div>

        <Button
          className="mt-1 w-full"
          variant={canAdd ? "default" : "secondary"}
          disabled={!canAdd}
          onClick={handleAdd}
        >
          {stockState === "loading" ? (
            <>
              <Loader2 className="h-4 w-4 animate-spin" /> Checking stock…
            </>
          ) : outOfStock ? (
            "Out of stock"
          ) : stockState === "error" ? (
            "Stock unavailable"
          ) : (
            <>
              <ShoppingCart className="h-4 w-4" /> Add to cart
            </>
          )}
        </Button>
      </div>
    </div>
  );
}
