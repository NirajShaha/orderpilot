"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import {
  AlertCircle,
  ChevronRight,
  ClipboardList,
  PackageOpen,
  RefreshCw,
} from "lucide-react";
import { StatusBadge } from "@/components/status-badge";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { apiGet, errorMessage } from "@/lib/api";
import type { Order } from "@/lib/types";
import { cn, formatDate, formatMoney } from "@/lib/utils";

export function AdminOrdersPanel({ token }: { token: string }) {
  const [orders, setOrders] = useState<Order[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [reloadKey, setReloadKey] = useState(0);

  useEffect(() => {
    let cancelled = false;
    apiGet<Order[]>("/orders/admin", { token })
      .then((data) => {
        if (cancelled) {
          return;
        }
        setOrders(Array.isArray(data) ? data : []);
        setError(null);
        setLoading(false);
      })
      .catch((err) => {
        if (cancelled) {
          return;
        }
        setError(errorMessage(err));
        setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [token, reloadKey]);

  function refresh() {
    setLoading(true);
    setError(null);
    setReloadKey((key) => key + 1);
  }

  return (
    <div>
      <div className="mb-4 flex flex-wrap items-end justify-between gap-3">
        <div>
          <h2 className="text-lg font-semibold tracking-tight text-slate-900">All orders</h2>
          <p className="mt-1 text-sm text-slate-500">
            The 100 most recent orders across all customers. Open an order to view its saga
            timeline and invoice.
          </p>
        </div>
        <Button variant="secondary" size="sm" onClick={refresh} disabled={loading}>
          <RefreshCw className={cn("h-4 w-4", loading && "animate-spin")} /> Refresh
        </Button>
      </div>

      {loading && orders.length === 0 ? (
        <div className="space-y-3">
          {Array.from({ length: 3 }).map((_, index) => (
            <Card key={index} className="space-y-3 p-5">
              <div className="flex items-center justify-between">
                <Skeleton className="h-6 w-40" />
                <Skeleton className="h-5 w-24" />
              </div>
              <Skeleton className="h-4 w-3/4" />
              <Skeleton className="h-3 w-1/3" />
            </Card>
          ))}
        </div>
      ) : error && orders.length === 0 ? (
        <Card className="flex flex-col items-center gap-3 border-dashed px-6 py-12 text-center">
          <span className="flex h-12 w-12 items-center justify-center rounded-full bg-rose-50 text-rose-600">
            <AlertCircle className="h-6 w-6" />
          </span>
          <div>
            <h2 className="font-semibold text-slate-900">Could not load orders</h2>
            <p className="mt-1 max-w-md text-sm text-slate-500">{error}</p>
          </div>
          <Button variant="secondary" onClick={refresh}>
            <RefreshCw className="h-4 w-4" /> Try again
          </Button>
        </Card>
      ) : orders.length === 0 ? (
        <Card className="flex flex-col items-center gap-3 border-dashed px-6 py-16 text-center">
          <span className="flex h-12 w-12 items-center justify-center rounded-full bg-slate-100 text-slate-500">
            <PackageOpen className="h-6 w-6" />
          </span>
          <div>
            <h2 className="font-semibold text-slate-900">No orders yet</h2>
            <p className="mt-1 max-w-sm text-sm text-slate-500">
              Customer orders will appear here as soon as they are placed.
            </p>
          </div>
        </Card>
      ) : (
        <>
          <ul className="space-y-3">
            {orders.map((order) => {
              const itemCount = order.items.reduce((sum, item) => sum + item.quantity, 0);
              const names = order.items
                .map((item) => `${item.productName} × ${item.quantity}`)
                .join(", ");
              return (
                <li key={order.id}>
                  <Link href={`/orders/${order.id}`} className="block">
                    <Card className="p-4 transition duration-200 hover:-translate-y-0.5 hover:border-indigo-200 hover:shadow-md sm:p-5">
                      <div className="flex flex-wrap items-center justify-between gap-3">
                        <div className="flex flex-wrap items-center gap-3">
                          <code className="rounded-lg bg-slate-100 px-2 py-1 font-mono text-xs font-semibold text-slate-600">
                            #{order.id.slice(0, 8)}
                          </code>
                          <StatusBadge status={order.status} />
                          <span className="text-xs text-slate-400">
                            Customer {order.userId.slice(0, 8)}
                          </span>
                        </div>
                        <span className="font-semibold text-slate-900">
                          {formatMoney(order.totalAmount, order.currency)}
                        </span>
                      </div>
                      <div className="mt-3 flex items-center justify-between gap-3">
                        <div className="min-w-0">
                          <p className="truncate text-sm text-slate-600">{names || "No items"}</p>
                          <p className="mt-1 text-xs text-slate-400">
                            {formatDate(order.createdAt)} · {itemCount} item
                            {itemCount === 1 ? "" : "s"}
                          </p>
                        </div>
                        <ChevronRight className="h-4 w-4 shrink-0 text-slate-300" />
                      </div>
                    </Card>
                  </Link>
                </li>
              );
            })}
          </ul>
          <p className="mt-6 flex items-center justify-center gap-1.5 text-xs text-slate-400">
            <ClipboardList className="h-3.5 w-3.5" /> Showing {orders.length} order
            {orders.length === 1 ? "" : "s"}
          </p>
        </>
      )}
    </div>
  );
}
