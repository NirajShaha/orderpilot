"use client";

import { useEffect, useState, type ChangeEvent, type FormEvent } from "react";
import Link from "next/link";
import {
  AlertCircle,
  Archive,
  Boxes,
  ClipboardList,
  Lightbulb,
  Loader2,
  Pencil,
  Plus,
  RefreshCw,
  RotateCcw,
  ShieldAlert,
} from "lucide-react";
import { toast } from "sonner";
import { AdminOrdersPanel } from "@/app/admin/orders-panel";
import { ProductImage } from "@/components/product-image";
import { Button, buttonVariants } from "@/components/ui/button";
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Skeleton } from "@/components/ui/skeleton";
import { Textarea } from "@/components/ui/textarea";
import { apiGet, apiPost, apiPut, errorMessage } from "@/lib/api";
import type { ImageUploadUrl, Product, Stock } from "@/lib/types";
import { useRequireAuth } from "@/lib/use-require-auth";
import { cn, formatMoney } from "@/lib/utils";

const CURRENCIES = ["INR", "USD", "EUR", "GBP"];
const ALLOWED_IMAGE_TYPES = ["image/png", "image/jpeg", "image/webp"];

interface ProductFormState {
  name: string;
  description: string;
  price: string;
  currency: string;
}

function validateProductForm(form: ProductFormState): string | null {
  const name = form.name.trim();
  if (!name) {
    return "Product name is required.";
  }
  if (name.length > 160) {
    return "Product name must be 160 characters or fewer.";
  }
  if (!form.description.trim()) {
    return "Description is required.";
  }
  if (form.description.trim().length > 2000) {
    return "Description must be 2000 characters or fewer.";
  }
  if (!/^\d{1,10}(\.\d{1,2})?$/.test(form.price.trim())) {
    return "Price must be a number with up to 10 digits and 2 decimals.";
  }
  if (!/^[A-Za-z]{3}$/.test(form.currency)) {
    return "Currency must be a 3-letter code.";
  }
  return null;
}

function ErrorBanner({ message }: { message: string }) {
  return (
    <div
      role="alert"
      className="flex items-start gap-2 rounded-xl border border-rose-200 bg-rose-50 px-3 py-2.5 text-xs text-rose-700"
    >
      <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
      <span>{message}</span>
    </div>
  );
}

function NewProductForm({
  token,
  onCreated,
}: {
  token: string;
  onCreated: (product: Product) => void;
}) {
  const [name, setName] = useState("");
  const [description, setDescription] = useState("");
  const [price, setPrice] = useState("");
  const [currency, setCurrency] = useState("INR");
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = { name, description, price, currency };
    const validation = validateProductForm(form);
    if (validation) {
      setError(validation);
      return;
    }
    setSaving(true);
    setError(null);
    try {
      const product = await apiPost<Product>(
        "/catalog/products",
        {
          name: name.trim(),
          description: description.trim(),
          price: Number(price),
          currency: currency.toUpperCase(),
        },
        { token },
      );
      onCreated(product);
      toast.success(`“${product.name}” created`);
      setName("");
      setDescription("");
      setPrice("");
      setCurrency("INR");
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setSaving(false);
    }
  }

  return (
    <Card className="lg:sticky lg:top-24">
      <CardHeader>
        <CardTitle className="flex items-center gap-2">
          <span className="flex h-8 w-8 items-center justify-center rounded-lg bg-indigo-50 text-indigo-600">
            <Plus className="h-4 w-4" />
          </span>
          New product
        </CardTitle>
        <CardDescription>
          Add a product to the catalog, then set its stock and upload an image.
        </CardDescription>
      </CardHeader>
      <CardContent>
        <form onSubmit={handleSubmit} className="space-y-4" noValidate>
          {error ? <ErrorBanner message={error} /> : null}
          <div className="space-y-2">
            <Label htmlFor="product-name">Name</Label>
            <Input
              id="product-name"
              placeholder="Wireless Mouse Pro"
              value={name}
              onChange={(event) => setName(event.target.value)}
              disabled={saving}
            />
          </div>
          <div className="space-y-2">
            <Label htmlFor="product-description">Description</Label>
            <Textarea
              id="product-description"
              rows={3}
              placeholder="Ergonomic wireless mouse with USB-C charging."
              value={description}
              onChange={(event) => setDescription(event.target.value)}
              disabled={saving}
            />
          </div>
          <div className="grid grid-cols-[1fr_110px] gap-3">
            <div className="space-y-2">
              <Label htmlFor="product-price">Price</Label>
              <Input
                id="product-price"
                type="number"
                min="0"
                step="0.01"
                placeholder="1499.00"
                value={price}
                onChange={(event) => setPrice(event.target.value)}
                disabled={saving}
              />
            </div>
            <div className="space-y-2">
              <Label htmlFor="product-currency">Currency</Label>
              <select
                id="product-currency"
                value={currency}
                onChange={(event) => setCurrency(event.target.value)}
                disabled={saving}
                className="flex h-10 w-full rounded-xl border border-slate-200 bg-white px-3 text-sm text-slate-900 shadow-sm transition focus-visible:border-indigo-400 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-indigo-500/15 disabled:opacity-60"
              >
                {CURRENCIES.map((code) => (
                  <option key={code} value={code}>
                    {code}
                  </option>
                ))}
              </select>
            </div>
          </div>
          <Button type="submit" className="w-full" disabled={saving}>
            {saving ? (
              <>
                <Loader2 className="h-4 w-4 animate-spin" /> Creating…
              </>
            ) : (
              <>
                <Plus className="h-4 w-4" /> Create product
              </>
            )}
          </Button>
        </form>
      </CardContent>
    </Card>
  );
}

function AdminProductCard({
  product,
  token,
  onUpdated,
}: {
  product: Product;
  token: string;
  onUpdated: (product: Product) => void;
}) {
  const [editing, setEditing] = useState(false);
  const [form, setForm] = useState<ProductFormState>({
    name: product.name,
    description: product.description,
    price: product.price.toFixed(2),
    currency: product.currency,
  });
  const [saving, setSaving] = useState(false);
  const [savingActive, setSavingActive] = useState(false);
  const [editError, setEditError] = useState<string | null>(null);

  const [stock, setStock] = useState<Stock | null>(null);
  const [stockInput, setStockInput] = useState("");
  const [stockState, setStockState] = useState<"loading" | "ready" | "error">("loading");
  const [savingStock, setSavingStock] = useState(false);
  const [uploading, setUploading] = useState(false);

  useEffect(() => {
    let cancelled = false;
    apiGet<Stock>(`/inventory/stock/${product.id}`)
      .then((data) => {
        if (!cancelled) {
          setStock(data);
          setStockInput(String(data.availableQuantity));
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

  function startEditing() {
    setForm({
      name: product.name,
      description: product.description,
      price: product.price.toFixed(2),
      currency: product.currency,
    });
    setEditError(null);
    setEditing(true);
  }

  async function saveEdit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const validation = validateProductForm(form);
    if (validation) {
      setEditError(validation);
      return;
    }
    setSaving(true);
    setEditError(null);
    try {
      const updated = await apiPut<Product>(
        `/catalog/products/${product.id}`,
        {
          name: form.name.trim(),
          description: form.description.trim(),
          price: Number(form.price),
          currency: form.currency.toUpperCase(),
          imageKey: product.imageKey,
        },
        { token },
      );
      onUpdated(updated);
      setEditing(false);
      toast.success("Product updated");
    } catch (err) {
      setEditError(errorMessage(err));
    } finally {
      setSaving(false);
    }
  }

  async function toggleActive() {
    setSavingActive(true);
    try {
      const updated = await apiPut<Product>(
        `/catalog/products/${product.id}/active`,
        { active: !product.active },
        { token },
      );
      onUpdated(updated);
      toast.success(updated.active ? "Product reactivated" : "Product deactivated");
    } catch (err) {
      toast.error(errorMessage(err));
    } finally {
      setSavingActive(false);
    }
  }

  async function saveStock(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const value = stockInput.trim();
    if (!/^\d+$/.test(value) || Number(value) > 1000000000) {
      toast.error("Stock must be a whole number of 0 or more.");
      return;
    }
    setSavingStock(true);
    try {
      const updated = await apiPut<Stock>(
        `/inventory/stock/${product.id}`,
        { availableQuantity: Number(value) },
        { token },
      );
      setStock(updated);
      setStockInput(String(updated.availableQuantity));
      setStockState("ready");
      toast.success(`Stock updated for ${product.name}`);
    } catch (err) {
      toast.error(errorMessage(err));
    } finally {
      setSavingStock(false);
    }
  }

  async function handleFile(event: ChangeEvent<HTMLInputElement>) {
    const input = event.target;
    const file = input.files?.[0];
    if (!file) {
      return;
    }
    input.value = "";
    if (!ALLOWED_IMAGE_TYPES.includes(file.type)) {
      toast.error("Upload a PNG, JPG or WEBP image.");
      return;
    }
    if (file.size > 5 * 1024 * 1024) {
      toast.error("Image must be 5 MB or smaller.");
      return;
    }
    setUploading(true);
    try {
      const upload = await apiPost<ImageUploadUrl>(
        `/catalog/products/${product.id}/image-upload-url`,
        { contentType: file.type },
        { token },
      );
      const putResponse = await fetch(upload.uploadUrl, {
        method: "PUT",
        headers: { "Content-Type": file.type },
        body: file,
      });
      if (!putResponse.ok) {
        throw new Error(
          `Storage upload failed (HTTP ${putResponse.status}). Check RustFS CORS settings.`,
        );
      }
      const updated = await apiPut<Product>(
        `/catalog/products/${product.id}/image`,
        { imageKey: upload.objectKey },
        { token },
      );
      onUpdated(updated);
      toast.success("Product image uploaded");
    } catch (err) {
      toast.error(errorMessage(err));
    } finally {
      setUploading(false);
    }
  }

  return (
    <Card
      className={cn("p-4 sm:p-5", !product.active && "border-amber-200 bg-amber-50/30")}
      data-product-id={product.id}
    >
      <div className="flex flex-col gap-4 sm:flex-row">
        <ProductImage
          productId={product.id}
          imageKey={product.imageKey}
          alt={product.name}
          className="h-28 w-28 shrink-0 rounded-xl"
        />
        <div className="min-w-0 flex-1">
          {editing ? (
            <form onSubmit={saveEdit} className="space-y-3" noValidate>
              {editError ? <ErrorBanner message={editError} /> : null}
              <div className="grid gap-3 sm:grid-cols-2">
                <div className="space-y-1.5">
                  <Label htmlFor={`edit-name-${product.id}`}>Name</Label>
                  <Input
                    id={`edit-name-${product.id}`}
                    value={form.name}
                    onChange={(event) => setForm({ ...form, name: event.target.value })}
                    disabled={saving}
                  />
                </div>
                <div className="space-y-1.5">
                  <Label htmlFor={`edit-price-${product.id}`}>Price</Label>
                  <div className="flex gap-2">
                    <Input
                      id={`edit-price-${product.id}`}
                      type="number"
                      min="0"
                      step="0.01"
                      className="flex-1"
                      value={form.price}
                      onChange={(event) => setForm({ ...form, price: event.target.value })}
                      disabled={saving}
                    />
                    <select
                      aria-label="Currency"
                      value={form.currency}
                      onChange={(event) => setForm({ ...form, currency: event.target.value })}
                      disabled={saving}
                      className="flex h-10 w-24 rounded-xl border border-slate-200 bg-white px-2 text-sm text-slate-900 shadow-sm focus-visible:border-indigo-400 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-indigo-500/15 disabled:opacity-60"
                    >
                      {CURRENCIES.map((code) => (
                        <option key={code} value={code}>
                          {code}
                        </option>
                      ))}
                    </select>
                  </div>
                </div>
              </div>
              <div className="space-y-1.5">
                <Label htmlFor={`edit-desc-${product.id}`}>Description</Label>
                <Textarea
                  id={`edit-desc-${product.id}`}
                  rows={2}
                  value={form.description}
                  onChange={(event) => setForm({ ...form, description: event.target.value })}
                  disabled={saving}
                />
              </div>
              <div className="flex gap-2">
                <Button type="submit" size="sm" disabled={saving}>
                  {saving ? (
                    <>
                      <Loader2 className="h-3.5 w-3.5 animate-spin" /> Saving…
                    </>
                  ) : (
                    "Save changes"
                  )}
                </Button>
                <Button
                  type="button"
                  variant="secondary"
                  size="sm"
                  onClick={() => setEditing(false)}
                  disabled={saving}
                >
                  Cancel
                </Button>
              </div>
            </form>
          ) : (
            <>
              <div className="flex flex-wrap items-start justify-between gap-2">
                <div className="min-w-0">
                  <div className="flex flex-wrap items-center gap-2">
                    <h3 className="font-semibold text-slate-900">{product.name}</h3>
                    {!product.active ? (
                      <span className="rounded-full border border-amber-200 bg-amber-50 px-2 py-0.5 text-[11px] font-medium text-amber-700">
                        Inactive
                      </span>
                    ) : null}
                  </div>
                  <p className="mt-0.5 text-sm font-medium text-indigo-600">
                    {formatMoney(product.price, product.currency)}
                  </p>
                </div>
                <div className="flex flex-wrap items-center gap-2">
                  <Button
                    variant="secondary"
                    size="sm"
                    onClick={startEditing}
                    disabled={savingActive}
                  >
                    <Pencil className="h-3.5 w-3.5" /> Edit
                  </Button>
                  <Button
                    variant="secondary"
                    size="sm"
                    onClick={() => void toggleActive()}
                    disabled={savingActive}
                    title={
                      product.active
                        ? "Hide from the storefront and block new orders"
                        : "Show again in the storefront"
                    }
                  >
                    {savingActive ? (
                      <Loader2 className="h-3.5 w-3.5 animate-spin" />
                    ) : product.active ? (
                      <Archive className="h-3.5 w-3.5" />
                    ) : (
                      <RotateCcw className="h-3.5 w-3.5" />
                    )}
                    {product.active ? "Deactivate" : "Activate"}
                  </Button>
                </div>
              </div>
              <p className="mt-2 text-sm leading-relaxed text-slate-500">{product.description}</p>
              <p className="mt-1 text-xs text-slate-400">
                Product ID {product.id}
                {product.active ? "" : " · hidden from storefront; existing orders are unaffected"}
              </p>
            </>
          )}

          <div className="mt-4 grid gap-4 border-t border-slate-100 pt-4 sm:grid-cols-2">
            <form onSubmit={saveStock} className="space-y-1.5">
              <Label
                htmlFor={`stock-${product.id}`}
                className="text-xs uppercase tracking-wide text-slate-500"
              >
                Stock
              </Label>
              <div className="flex items-center gap-2">
                <Input
                  id={`stock-${product.id}`}
                  type="number"
                  min={0}
                  step={1}
                  value={stockInput}
                  onChange={(event) => setStockInput(event.target.value)}
                  className="h-9 w-24"
                  disabled={savingStock || stockState === "loading"}
                />
                <Button
                  type="submit"
                  size="sm"
                  variant="secondary"
                  disabled={savingStock || stockState === "loading"}
                >
                  {savingStock ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : "Save"}
                </Button>
              </div>
              <p className="text-xs text-slate-400">
                {stockState === "loading"
                  ? "Loading stock…"
                  : stockState === "error"
                    ? "Stock unavailable"
                    : `Available ${stock?.availableQuantity ?? 0} · Reserved ${stock?.reservedQuantity ?? 0}`}
              </p>
            </form>

            <div className="space-y-1.5">
              <Label className="text-xs uppercase tracking-wide text-slate-500">
                Product image
              </Label>
              <input
                type="file"
                accept="image/png,image/jpeg,image/webp"
                onChange={(event) => void handleFile(event)}
                disabled={uploading}
                className="block w-full cursor-pointer text-xs text-slate-500 file:mr-3 file:cursor-pointer file:rounded-lg file:border-0 file:bg-indigo-50 file:px-3 file:py-1.5 file:text-xs file:font-medium file:text-indigo-700 hover:file:bg-indigo-100 disabled:cursor-not-allowed disabled:opacity-60"
              />
              <p className="text-xs text-slate-400">
                {uploading
                  ? "Uploading to RustFS…"
                  : "PNG, JPG or WEBP · up to 5 MB · direct presigned upload"}
              </p>
            </div>
          </div>
        </div>
      </div>
    </Card>
  );
}

export default function AdminPage() {
  const { user, token, ready } = useRequireAuth();
  const [products, setProducts] = useState<Product[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [reloadKey, setReloadKey] = useState(0);
  const [tab, setTab] = useState<"catalog" | "orders">("catalog");

  useEffect(() => {
    if (!token) {
      return;
    }
    let cancelled = false;
    apiGet<Product[]>("/catalog/products/admin", { token })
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
  }, [token, reloadKey]);

  function refresh() {
    setLoading(true);
    setError(null);
    setReloadKey((key) => key + 1);
  }

  if (!ready || !token) {
    return (
      <div className="flex flex-1 items-center justify-center py-24">
        <Loader2 className="h-6 w-6 animate-spin text-indigo-500" />
      </div>
    );
  }

  if (user?.role !== "ADMIN") {
    return (
      <div className="mx-auto flex w-full max-w-lg flex-1 flex-col items-center justify-center px-4 py-20 text-center">
        <span className="flex h-14 w-14 items-center justify-center rounded-2xl bg-amber-50 text-amber-600">
          <ShieldAlert className="h-7 w-7" />
        </span>
        <h1 className="mt-5 text-2xl font-semibold tracking-tight text-slate-900">
          Admin access required
        </h1>
        <p className="mt-2 text-sm text-slate-500">
          This area is only available to accounts with the ADMIN role. Sign in with an admin
          account to manage products, stock and images.
        </p>
        <Link href="/" className={buttonVariants({ className: "mt-6" })}>
          Back to shop
        </Link>
      </div>
    );
  }

  const handleCreated = (product: Product) => {
    setProducts((current) =>
      [...current, product].sort((a, b) => a.name.localeCompare(b.name)),
    );
  };

  const handleUpdated = (product: Product) => {
    setProducts((current) =>
      current
        .map((item) => (item.id === product.id ? product : item))
        .sort((a, b) => a.name.localeCompare(b.name)),
    );
  };

  return (
    <div className="mx-auto w-full max-w-6xl px-4 py-8 sm:px-6 lg:px-8">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold tracking-tight text-slate-900">Admin console</h1>
          <p className="mt-1 text-sm text-slate-500">
            Manage catalog products, stock and images, and review orders across all customers.
          </p>
        </div>
        {tab === "catalog" ? (
          <Button variant="secondary" size="sm" onClick={refresh} disabled={loading}>
            <RefreshCw className={cn("h-4 w-4", loading && "animate-spin")} /> Refresh
          </Button>
        ) : null}
      </div>

      <div className="mt-5 inline-flex rounded-xl border border-slate-200 bg-white p-1 shadow-sm">
        <button
          type="button"
          onClick={() => setTab("catalog")}
          aria-pressed={tab === "catalog"}
          className={cn(
            "inline-flex cursor-pointer items-center gap-1.5 rounded-lg px-3 py-1.5 text-sm font-medium transition",
            tab === "catalog"
              ? "bg-indigo-600 text-white shadow-sm"
              : "text-slate-600 hover:bg-slate-50",
          )}
        >
          <Boxes className="h-4 w-4" /> Catalog
        </button>
        <button
          type="button"
          onClick={() => setTab("orders")}
          aria-pressed={tab === "orders"}
          className={cn(
            "inline-flex cursor-pointer items-center gap-1.5 rounded-lg px-3 py-1.5 text-sm font-medium transition",
            tab === "orders"
              ? "bg-indigo-600 text-white shadow-sm"
              : "text-slate-600 hover:bg-slate-50",
          )}
        >
          <ClipboardList className="h-4 w-4" /> Orders
        </button>
      </div>

      {tab === "orders" ? (
        <div className="mt-6">
          <AdminOrdersPanel token={token} />
        </div>
      ) : (
      <div className="mt-6 grid items-start gap-6 lg:grid-cols-[320px_1fr]">
        <NewProductForm token={token} onCreated={handleCreated} />

        <div className="space-y-4">
          <div className="flex items-start gap-2 rounded-xl border border-indigo-100 bg-indigo-50/70 px-4 py-3 text-xs leading-relaxed text-indigo-900">
            <Lightbulb className="mt-0.5 h-4 w-4 shrink-0" />
            <p>
              Demo tip: the mock payment provider declines any order above <strong>50,000</strong>.
              Use it to watch an order get cancelled and reserved stock released. Orders not
              confirmed within 30 seconds expire automatically.
            </p>
          </div>

          {loading ? (
            <div className="space-y-4">
              {Array.from({ length: 3 }).map((_, index) => (
                <Card key={index} className="p-5">
                  <div className="flex gap-4">
                    <Skeleton className="h-28 w-28 rounded-xl" />
                    <div className="flex-1 space-y-3">
                      <Skeleton className="h-5 w-1/2" />
                      <Skeleton className="h-4 w-full" />
                      <Skeleton className="h-4 w-2/3" />
                    </div>
                  </div>
                </Card>
              ))}
            </div>
          ) : error && products.length === 0 ? (
            <Card className="flex flex-col items-center gap-3 border-dashed px-6 py-12 text-center">
              <span className="flex h-12 w-12 items-center justify-center rounded-full bg-rose-50 text-rose-600">
                <AlertCircle className="h-6 w-6" />
              </span>
              <div>
                <h2 className="font-semibold text-slate-900">Could not load products</h2>
                <p className="mt-1 max-w-md text-sm text-slate-500">{error}</p>
              </div>
              <Button variant="secondary" onClick={refresh}>
                <RefreshCw className="h-4 w-4" /> Try again
              </Button>
            </Card>
          ) : products.length === 0 ? (
            <Card className="border-dashed px-6 py-12 text-center">
              <h2 className="font-semibold text-slate-900">No products yet</h2>
              <p className="mt-1 text-sm text-slate-500">
                Use the form to create your first product.
              </p>
            </Card>
          ) : (
            <div className="space-y-4">
              {products.map((product) => (
                <AdminProductCard
                  key={product.id}
                  product={product}
                  token={token}
                  onUpdated={handleUpdated}
                />
              ))}
            </div>
          )}
        </div>
      </div>
      )}
    </div>
  );
}
