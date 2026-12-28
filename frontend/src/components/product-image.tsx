"use client";

import { useEffect, useState } from "react";
import { ImageOff, Package } from "lucide-react";
import { apiGet } from "@/lib/api";
import type { ProductImageUrl } from "@/lib/types";
import { cn } from "@/lib/utils";

interface CacheEntry {
  url: string;
  expiresAt: number;
}

const cache = new Map<string, CacheEntry>();
const inflight = new Map<string, Promise<ProductImageUrl>>();

function loadImageUrl(productId: number, imageKey: string): Promise<ProductImageUrl> {
  const key = `${productId}:${imageKey}`;
  const hit = cache.get(key);
  if (hit && hit.expiresAt > Date.now()) {
    return Promise.resolve({
      url: hit.url,
      expiresInSeconds: Math.max(1, Math.floor((hit.expiresAt - Date.now()) / 1000)),
    });
  }
  let promise = inflight.get(key);
  if (!promise) {
    promise = apiGet<ProductImageUrl>(`/catalog/products/${productId}/image-url`)
      .then((res) => {
        const ttl = Math.max(30, res.expiresInSeconds - 30);
        cache.set(key, { url: res.url, expiresAt: Date.now() + ttl * 1000 });
        return res;
      })
      .finally(() => {
        inflight.delete(key);
      });
    inflight.set(key, promise);
  }
  return promise;
}

export function ProductImage({
  productId,
  imageKey,
  alt,
  className,
  iconClassName,
}: {
  productId: number;
  imageKey: string | null;
  alt: string;
  className?: string;
  iconClassName?: string;
}) {
  const [url, setUrl] = useState<string | null>(null);
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    if (!imageKey) {
      return;
    }
    let cancelled = false;
    loadImageUrl(productId, imageKey)
      .then((res) => {
        if (!cancelled) {
          setUrl(res.url);
          setFailed(false);
        }
      })
      .catch(() => {
        if (!cancelled) {
          setFailed(true);
        }
      });
    return () => {
      cancelled = true;
    };
  }, [productId, imageKey]);

  const showImage = !!imageKey && !!url && !failed;

  return (
    <div
      className={cn(
        "relative flex items-center justify-center overflow-hidden bg-gradient-to-br from-slate-100 via-white to-indigo-50",
        className,
      )}
    >
      {showImage ? (
        // eslint-disable-next-line @next/next/no-img-element
        <img
          src={url}
          alt={alt}
          className="h-full w-full object-cover"
          loading="lazy"
          onError={() => setFailed(true)}
        />
      ) : failed ? (
        <div className="flex flex-col items-center gap-1 px-2 text-center text-slate-400">
          <ImageOff className={cn("h-6 w-6", iconClassName)} />
          <span className="text-[10px] font-medium uppercase tracking-wide">Image unavailable</span>
        </div>
      ) : (
        <Package className={cn("h-9 w-9 text-indigo-300", iconClassName)} strokeWidth={1.5} />
      )}
    </div>
  );
}
