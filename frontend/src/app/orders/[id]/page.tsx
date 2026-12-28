"use client";

import { Suspense, useEffect, useRef, useState } from "react";
import Link from "next/link";
import { useParams } from "next/navigation";
import {
  AlertCircle,
  ArrowLeft,
  Check,
  Clock,
  ExternalLink,
  FileText,
  Loader2,
  RefreshCw,
  XCircle,
} from "lucide-react";
import { toast } from "sonner";
import { StatusBadge, isFinalStatus } from "@/components/status-badge";
import { Button, buttonVariants } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { ApiError, apiGet, errorMessage } from "@/lib/api";
import type { InvoiceUrl, Order, OrderStatus } from "@/lib/types";
import { useRequireAuth } from "@/lib/use-require-auth";
import { cn, formatDate, formatMoney } from "@/lib/utils";

type StepState = "done" | "active" | "upcoming";

function buildSteps(status: OrderStatus) {
  const steps: Array<{ key: string; label: string; description: string }> = [
    { key: "placed", label: "Order placed", description: "We received your order" },
    { key: "stock", label: "Stock reserved", description: "Inventory locked for your items" },
    { key: "payment", label: "Payment processed", description: "Mock provider captured the total" },
    { key: "confirmed", label: "Confirmed", description: "Invoice available as PDF" },
  ];
  const reached = status === "PENDING" ? 1 : status === "INVENTORY_RESERVED" ? 2 : status === "CONFIRMED" ? 4 : 0;
  return steps.map((step, index) => {
    let state: StepState = "upcoming";
    if (index < reached) {
      state = "done";
    } else if (index === reached && reached < 4) {
      state = "active";
    }
    return { ...step, state };
  });
}

function OrderDetailContent() {
  const params = useParams<{ id: string }>();
  const orderId = Array.isArray(params.id) ? params.id[0] : params.id;
  const { token, ready } = useRequireAuth();
  const [order, setOrder] = useState<Order | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [notFound, setNotFound] = useState(false);
  const [reloadKey, setReloadKey] = useState(0);
  const prevStatusRef = useRef<OrderStatus | null>(null);

  const [invoiceUrl, setInvoiceUrl] = useState<string | null>(null);
  const [invoiceError, setInvoiceError] = useState(false);
  const [invoiceKey, setInvoiceKey] = useState(0);

  useEffect(() => {
    if (!token || !orderId) {
      return;
    }
    prevStatusRef.current = null;
    let cancelled = false;
    let timer: ReturnType<typeof setTimeout> | undefined;

    const run = async () => {
      try {
        const data = await apiGet<Order>(`/orders/${orderId}`, { token });
        if (cancelled) {
          return;
        }
        const previous = prevStatusRef.current;
        if (previous && previous !== data.status) {
          if (data.status === "CONFIRMED") {
            toast.success("Order confirmed — your invoice is ready");
          } else if (data.status === "CANCELLED") {
            toast.error("Order cancelled — any reserved stock was released");
          }
        }
        prevStatusRef.current = data.status;
        setOrder(data);
        setError(null);
        setNotFound(false);
        setLoading(false);
        if (!isFinalStatus(data.status)) {
          timer = setTimeout(() => void run(), 2500);
        }
      } catch (err) {
        if (cancelled) {
          return;
        }
        setLoading(false);
        if (err instanceof ApiError && err.status === 404) {
          setNotFound(true);
        } else {
          setError(errorMessage(err));
        }
      }
    };

    void run();
    return () => {
      cancelled = true;
      if (timer) {
        clearTimeout(timer);
      }
    };
  }, [token, orderId, reloadKey]);

  const confirmed = order?.status === "CONFIRMED";

  useEffect(() => {
    if (!token || !confirmed || !orderId) {
      return;
    }
    let cancelled = false;
    apiGet<InvoiceUrl>(`/orders/${orderId}/invoice-url`, { token })
      .then((res) => {
        if (!cancelled) {
          setInvoiceUrl(res.url);
          setInvoiceError(false);
        }
      })
      .catch(() => {
        if (!cancelled) {
          setInvoiceUrl(null);
          setInvoiceError(true);
        }
      });
    return () => {
      cancelled = true;
    };
  }, [token, confirmed, orderId, invoiceKey]);

  if (!ready) {
    return (
      <div className="flex flex-1 items-center justify-center py-24">
        <Loader2 className="h-6 w-6 animate-spin text-indigo-500" />
      </div>
    );
  }

  return (
    <div className="mx-auto w-full max-w-4xl px-4 py-8 sm:px-6 lg:px-8">
      <Link
        href="/orders"
        className="inline-flex items-center gap-1.5 text-sm font-medium text-slate-500 transition-colors hover:text-indigo-600"
      >
        <ArrowLeft className="h-4 w-4" /> All orders
      </Link>

      {loading && !order ? (
        <div className="mt-5 space-y-5">
          <Card className="space-y-4 p-6">
            <div className="flex items-center justify-between">
              <Skeleton className="h-7 w-48" />
              <Skeleton className="h-6 w-24 rounded-full" />
            </div>
            <Skeleton className="h-4 w-64" />
          </Card>
          <Card className="space-y-4 p-6">
            <Skeleton className="h-5 w-40" />
            <div className="grid gap-4 sm:grid-cols-4">
              {Array.from({ length: 4 }).map((_, index) => (
                <Skeleton key={index} className="h-16 w-full" />
              ))}
            </div>
          </Card>
          <Card className="space-y-3 p-6">
            <Skeleton className="h-5 w-24" />
            <Skeleton className="h-4 w-full" />
            <Skeleton className="h-4 w-full" />
            <Skeleton className="h-5 w-40" />
          </Card>
        </div>
      ) : notFound ? (
        <Card className="mt-5 flex flex-col items-center gap-3 border-dashed px-6 py-16 text-center">
          <span className="flex h-12 w-12 items-center justify-center rounded-full bg-slate-100 text-slate-500">
            <FileText className="h-6 w-6" />
          </span>
          <div>
            <h1 className="text-lg font-semibold text-slate-900">Order not found</h1>
            <p className="mt-1 text-sm text-slate-500">
              This order does not exist or belongs to another account.
            </p>
          </div>
          <Link href="/orders" className={buttonVariants({ variant: "secondary" })}>
            Back to orders
          </Link>
        </Card>
      ) : error && !order ? (
        <Card className="mt-5 flex flex-col items-center gap-3 border-dashed px-6 py-12 text-center">
          <span className="flex h-12 w-12 items-center justify-center rounded-full bg-rose-50 text-rose-600">
            <AlertCircle className="h-6 w-6" />
          </span>
          <div>
            <h1 className="font-semibold text-slate-900">Could not load this order</h1>
            <p className="mt-1 max-w-md text-sm text-slate-500">{error}</p>
          </div>
          <Button variant="secondary" onClick={() => setReloadKey((key) => key + 1)}>
            <RefreshCw className="h-4 w-4" /> Try again
          </Button>
        </Card>
      ) : order ? (
        <div className="mt-5 space-y-5">
          <Card className="p-5 sm:p-6">
            <div className="flex flex-wrap items-start justify-between gap-4">
              <div>
                <div className="flex flex-wrap items-center gap-3">
                  <h1 className="text-2xl font-semibold tracking-tight text-slate-900">
                    Order #{order.id.slice(0, 8)}
                  </h1>
                  <StatusBadge status={order.status} />
                </div>
                <p className="mt-2 flex flex-wrap items-center gap-x-3 gap-y-1 text-sm text-slate-500">
                  <span className="inline-flex items-center gap-1.5">
                    <Clock className="h-3.5 w-3.5" /> Placed {formatDate(order.createdAt)}
                  </span>
                  <code className="rounded bg-slate-100 px-1.5 py-0.5 font-mono text-[11px] text-slate-500">
                    {order.id}
                  </code>
                </p>
              </div>
              <div className="text-right">
                <p className="text-xs font-medium uppercase tracking-wide text-slate-400">Total</p>
                <p className="text-xl font-semibold text-slate-900">
                  {formatMoney(order.totalAmount, order.currency)}
                </p>
              </div>
            </div>
            {!isFinalStatus(order.status) ? (
              <p className="mt-4 inline-flex items-center gap-2 text-xs font-medium text-indigo-600">
                <span className="relative flex h-2 w-2">
                  <span className="absolute inline-flex h-full w-full animate-ping rounded-full bg-indigo-400 opacity-75" />
                  <span className="relative inline-flex h-2 w-2 rounded-full bg-indigo-500" />
                </span>
                Live — updating automatically
              </p>
            ) : null}
          </Card>

          {order.status === "CANCELLED" ? (
            <Card className="border-rose-200 bg-rose-50/60 p-5 sm:p-6">
              <div className="flex gap-3">
                <span className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-rose-100 text-rose-600">
                  <XCircle className="h-5 w-5" />
                </span>
                <div>
                  <h2 className="font-semibold text-rose-900">This order was cancelled</h2>
                  <p className="mt-1 text-sm leading-relaxed text-rose-800">
                    Stock could not be reserved, the mock payment was declined (orders above
                    50,000 are declined), or the order expired before it was confirmed. Any
                    reserved stock was released back to inventory.
                  </p>
                </div>
              </div>
            </Card>
          ) : (
            <Card className="p-5 sm:p-6">
              <h2 className="text-base font-semibold text-slate-900">Order progress</h2>
              <p className="mt-1 text-sm text-slate-500">
                Kafka events move the order from inventory reservation to payment and
                confirmation. Unconfirmed orders expire automatically after 30 seconds.
              </p>
              <ol className="mt-5 grid gap-4 sm:grid-cols-4">
                {buildSteps(order.status).map((step, index) => (
                  <li key={step.key} className="flex items-start gap-3 sm:flex-col sm:gap-2">
                    <span
                      className={cn(
                        "flex h-8 w-8 shrink-0 items-center justify-center rounded-full border text-xs font-semibold",
                        step.state === "done" && "border-emerald-200 bg-emerald-50 text-emerald-600",
                        step.state === "active" && "border-indigo-200 bg-indigo-50 text-indigo-600",
                        step.state === "upcoming" && "border-slate-200 bg-white text-slate-400",
                      )}
                    >
                      {step.state === "done" ? (
                        <Check className="h-4 w-4" />
                      ) : step.state === "active" ? (
                        <Loader2 className="h-4 w-4 animate-spin" />
                      ) : (
                        index + 1
                      )}
                    </span>
                    <div>
                      <p
                        className={cn(
                          "text-sm font-medium",
                          step.state === "upcoming" ? "text-slate-400" : "text-slate-900",
                        )}
                      >
                        {step.label}
                      </p>
                      <p className="mt-0.5 text-xs leading-relaxed text-slate-500">
                        {step.description}
                      </p>
                    </div>
                  </li>
                ))}
              </ol>
            </Card>
          )}

          <Card className="overflow-hidden">
            <div className="border-b border-slate-100 px-5 py-4 sm:px-6">
              <h2 className="text-base font-semibold text-slate-900">Items</h2>
            </div>
            <ul className="divide-y divide-slate-100">
              {order.items.map((item) => (
                <li
                  key={item.id}
                  className="flex flex-wrap items-center justify-between gap-3 px-5 py-4 sm:px-6"
                >
                  <div className="min-w-0">
                    <p className="font-medium text-slate-900">{item.productName}</p>
                    <p className="mt-0.5 text-xs text-slate-500">
                      {item.quantity} × {formatMoney(item.unitPrice, order.currency)}
                    </p>
                  </div>
                  <span className="text-sm font-semibold text-slate-900">
                    {formatMoney(item.lineTotal, order.currency)}
                  </span>
                </li>
              ))}
            </ul>
            <div className="flex items-center justify-between border-t border-slate-200 bg-slate-50/60 px-5 py-4 sm:px-6">
              <span className="text-sm font-medium text-slate-600">Total</span>
              <span className="text-lg font-semibold text-slate-900">
                {formatMoney(order.totalAmount, order.currency)}
              </span>
            </div>
          </Card>

          <Card className="p-5 sm:p-6">
            <div className="flex flex-wrap items-start justify-between gap-4">
              <div className="flex gap-3">
                <span
                  className={cn(
                    "flex h-10 w-10 shrink-0 items-center justify-center rounded-xl",
                    confirmed ? "bg-emerald-50 text-emerald-600" : "bg-slate-100 text-slate-400",
                  )}
                >
                  <FileText className="h-5 w-5" />
                </span>
                <div>
                  <h2 className="text-base font-semibold text-slate-900">Invoice</h2>
                  <p className="mt-1 max-w-lg text-sm text-slate-500">
                    {confirmed
                      ? "Your PDF invoice is generated on demand and stored in RustFS. The download link is valid for 15 minutes."
                      : order.status === "CANCELLED"
                        ? "Invoices are only issued for confirmed orders."
                        : "Your invoice is generated as soon as the order is confirmed."}
                  </p>
                </div>
              </div>
              {confirmed ? (
                <div className="flex flex-wrap items-center gap-2">
                  {invoiceUrl ? (
                    <a
                      href={invoiceUrl}
                      target="_blank"
                      rel="noopener noreferrer"
                      className={buttonVariants({})}
                    >
                      <FileText className="h-4 w-4" /> Download invoice PDF{" "}
                      <ExternalLink className="h-3.5 w-3.5" />
                    </a>
                  ) : invoiceError ? (
                    <span className="text-sm text-rose-600">Could not prepare the invoice.</span>
                  ) : (
                    <span className="inline-flex items-center gap-2 text-sm text-slate-500">
                      <Loader2 className="h-4 w-4 animate-spin" /> Preparing invoice…
                    </span>
                  )}
                  <Button
                    variant="ghost"
                    size="sm"
                    onClick={() => {
                      setInvoiceUrl(null);
                      setInvoiceError(false);
                      setInvoiceKey((key) => key + 1);
                    }}
                    title="Generate a fresh download link"
                  >
                    <RefreshCw className="h-3.5 w-3.5" /> Refresh link
                  </Button>
                </div>
              ) : null}
            </div>
          </Card>
        </div>
      ) : null}
    </div>
  );
}

export default function OrderDetailPage() {
  return (
    <Suspense
      fallback={
        <div className="flex flex-1 items-center justify-center py-24">
          <Loader2 className="h-6 w-6 animate-spin text-indigo-500" />
        </div>
      }
    >
      <OrderDetailContent />
    </Suspense>
  );
}
