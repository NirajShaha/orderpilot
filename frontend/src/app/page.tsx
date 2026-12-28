"use client";

import { useEffect, useMemo, useState } from "react";
import Link from "next/link";
import {
  AlertCircle,
  ArrowDown,
  ArrowRight,
  BellRing,
  Bot,
  Boxes,
  CheckCircle2,
  CreditCard,
  PackageOpen,
  RefreshCw,
  Search,
  ShieldCheck,
  Sparkles,
  Workflow,
} from "lucide-react";
import { ProductCard } from "@/components/product-card";
import { Button, buttonVariants } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Skeleton } from "@/components/ui/skeleton";
import { apiGet, errorMessage } from "@/lib/api";
import type { Product } from "@/lib/types";
import { cn } from "@/lib/utils";

const FEATURES = [
  {
    icon: Workflow,
    title: "Kafka saga",
    description:
      "Order, inventory and payment coordinate through a transactional outbox and versioned events.",
  },
  {
    icon: Boxes,
    title: "No overselling",
    description:
      "Redis locks and pessimistic database rows keep every reservation consistent under load.",
  },
  {
    icon: BellRing,
    title: "Retries built in",
    description:
      "RabbitMQ handles delayed order expiry plus notification retries with a dead-letter queue.",
  },
  {
    icon: Bot,
    title: "AI with tools",
    description:
      "A Spring AI assistant reads the live catalog, stock levels and your own orders on demand.",
  },
];

const SAGA_STEPS = [
  { icon: CheckCircle2, title: "Order placed", detail: "Saved with an outbox event" },
  { icon: Boxes, title: "Stock reserved", detail: "Redis lock + row-level lock" },
  { icon: CreditCard, title: "Payment captured", detail: "Mock provider up to 50,000" },
  { icon: ShieldCheck, title: "Confirmed", detail: "Invoice PDF stored in RustFS" },
];

export default function HomePage() {
  const [products, setProducts] = useState<Product[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [query, setQuery] = useState("");
  const [reloadKey, setReloadKey] = useState(0);

  useEffect(() => {
    let cancelled = false;
    apiGet<Product[]>("/catalog/products")
      .then((data) => {
        if (cancelled) {
          return;
        }
        setProducts(Array.isArray(data) ? data : []);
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
  }, [reloadKey]);

  function refreshProducts() {
    setLoading(true);
    setError(null);
    setReloadKey((key) => key + 1);
  }

  const filtered = useMemo(() => {
    const needle = query.trim().toLowerCase();
    if (!needle) {
      return products;
    }
    return products.filter(
      (product) =>
        product.name.toLowerCase().includes(needle) ||
        product.description.toLowerCase().includes(needle),
    );
  }, [products, query]);

  return (
    <div className="mx-auto w-full max-w-6xl px-4 py-8 sm:px-6 lg:px-8">
      <section className="relative overflow-hidden rounded-3xl bg-slate-950 text-white shadow-xl shadow-slate-900/10">
        <div className="bg-grid absolute inset-0 opacity-70" />
        <div className="absolute -left-24 -top-24 h-72 w-72 rounded-full bg-indigo-500/30 blur-3xl" />
        <div className="absolute -bottom-32 right-0 h-80 w-80 rounded-full bg-violet-500/25 blur-3xl" />
        <div className="relative grid gap-10 px-6 py-12 sm:px-10 sm:py-16 lg:grid-cols-[1.15fr_0.85fr] lg:items-center">
          <div>
            <span className="inline-flex items-center gap-2 rounded-full border border-white/15 bg-white/10 px-3 py-1 text-xs font-medium text-indigo-100 backdrop-blur">
              <Sparkles className="h-3.5 w-3.5" />
              Event-driven order platform
            </span>
            <h1 className="mt-5 text-4xl font-semibold tracking-tight sm:text-5xl">
              From cart to confirmed order,{" "}
              <span className="bg-gradient-to-r from-indigo-300 to-violet-300 bg-clip-text text-transparent">
                without the chaos.
              </span>
            </h1>
            <p className="mt-4 max-w-xl text-base leading-relaxed text-slate-300 sm:text-lg">
              OrderPilot reserves stock, captures payment and sends notifications through a
              Kafka-powered microservices pipeline — with an AI assistant that answers questions
              about products, stock and your orders.
            </p>
            <div className="mt-8 flex flex-wrap gap-3">
              <a
                href="#products"
                className={buttonVariants({
                  size: "lg",
                  variant: "secondary",
                  className: "border-transparent bg-white text-slate-900 hover:bg-slate-100",
                })}
              >
                Browse products <ArrowDown className="h-4 w-4" />
              </a>
              <Link
                href="/assistant"
                className={buttonVariants({
                  size: "lg",
                  variant: "secondary",
                  className: "border-white/20 bg-white/10 text-white hover:bg-white/20 hover:text-white",
                })}
              >
                <Sparkles className="h-4 w-4" /> Ask the assistant
              </Link>
            </div>
          </div>

          <div className="rounded-2xl border border-white/10 bg-white/[0.06] p-5 backdrop-blur">
            <p className="text-xs font-semibold uppercase tracking-wider text-indigo-200">
              Order saga
            </p>
            <ol className="mt-4 space-y-3">
              {SAGA_STEPS.map((step, index) => (
                <li key={step.title} className="flex items-center gap-3">
                  <span className="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg bg-white/10 text-indigo-200">
                    <step.icon className="h-4 w-4" />
                  </span>
                  <div className="min-w-0 flex-1">
                    <p className="text-sm font-medium text-white">{step.title}</p>
                    <p className="text-xs text-slate-400">{step.detail}</p>
                  </div>
                  {index < SAGA_STEPS.length - 1 ? (
                    <ArrowRight className="h-3.5 w-3.5 shrink-0 text-slate-500" />
                  ) : null}
                </li>
              ))}
            </ol>
            <div className="mt-4 flex items-center gap-2 rounded-xl bg-emerald-400/10 px-3 py-2 text-xs text-emerald-200">
              <ShieldCheck className="h-4 w-4 shrink-0" />
              Transactional outbox + idempotent consumers
            </div>
          </div>
        </div>
      </section>

      <section className="mt-8 grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        {FEATURES.map((feature) => (
          <Card key={feature.title} className="p-5">
            <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-indigo-50 text-indigo-600">
              <feature.icon className="h-5 w-5" />
            </span>
            <h2 className="mt-3 text-sm font-semibold text-slate-900">{feature.title}</h2>
            <p className="mt-1 text-sm leading-relaxed text-slate-500">{feature.description}</p>
          </Card>
        ))}
      </section>

      <section id="products" className="mt-12 scroll-mt-24">
        <div className="flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
          <div>
            <h2 className="text-2xl font-semibold tracking-tight text-slate-900">Shop products</h2>
            <p className="mt-1 text-sm text-slate-500">
              Live stock is checked for every product before you can add it to your cart.
            </p>
          </div>
          <div className="flex items-center gap-2">
            <div className="relative w-full sm:w-64">
              <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" />
              <Input
                value={query}
                onChange={(event) => setQuery(event.target.value)}
                placeholder="Search products…"
                aria-label="Search products"
                className="pl-9"
              />
            </div>
            <Button
              variant="secondary"
              size="icon"
              onClick={refreshProducts}
              title="Refresh products"
              aria-label="Refresh products"
              disabled={loading}
            >
              <RefreshCw className={cn("h-4 w-4", loading && "animate-spin")} />
            </Button>
          </div>
        </div>

        <div className="mt-6">
          {loading ? (
            <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
              {Array.from({ length: 6 }).map((_, index) => (
                <div
                  key={index}
                  className="overflow-hidden rounded-2xl border border-slate-200/80 bg-white"
                >
                  <Skeleton className="aspect-[4/3] w-full rounded-none" />
                  <div className="space-y-3 p-4">
                    <div className="flex justify-between gap-3">
                      <Skeleton className="h-5 w-1/2" />
                      <Skeleton className="h-5 w-20" />
                    </div>
                    <Skeleton className="h-4 w-full" />
                    <Skeleton className="h-4 w-2/3" />
                    <Skeleton className="h-10 w-full rounded-xl" />
                  </div>
                </div>
              ))}
            </div>
          ) : error ? (
            <Card className="flex flex-col items-center gap-3 border-dashed px-6 py-12 text-center">
              <span className="flex h-12 w-12 items-center justify-center rounded-full bg-rose-50 text-rose-600">
                <AlertCircle className="h-6 w-6" />
              </span>
              <div>
                <h3 className="font-semibold text-slate-900">Could not load products</h3>
                <p className="mt-1 max-w-md text-sm text-slate-500">{error}</p>
              </div>
              <Button onClick={refreshProducts} variant="secondary">
                <RefreshCw className="h-4 w-4" /> Try again
              </Button>
            </Card>
          ) : filtered.length === 0 ? (
            <Card className="flex flex-col items-center gap-3 border-dashed px-6 py-12 text-center">
              <span className="flex h-12 w-12 items-center justify-center rounded-full bg-slate-100 text-slate-500">
                <PackageOpen className="h-6 w-6" />
              </span>
              <div>
                <h3 className="font-semibold text-slate-900">
                  {products.length === 0 ? "No products yet" : "No matching products"}
                </h3>
                <p className="mt-1 max-w-md text-sm text-slate-500">
                  {products.length === 0
                    ? "Sign in as an admin and add your first product from the admin page."
                    : `Nothing matched “${query.trim()}”. Try a different search.`}
                </p>
              </div>
              {products.length === 0 ? (
                <Link href="/admin" className={buttonVariants({ variant: "secondary" })}>
                  Open admin
                </Link>
              ) : (
                <Button variant="secondary" onClick={() => setQuery("")}>
                  Clear search
                </Button>
              )}
            </Card>
          ) : (
            <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
              {filtered.map((product) => (
                <ProductCard key={product.id} product={product} />
              ))}
            </div>
          )}
        </div>
      </section>
    </div>
  );
}
