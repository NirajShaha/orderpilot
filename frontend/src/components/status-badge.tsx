import { cn } from "@/lib/utils";
import type { OrderStatus } from "@/lib/types";

const STATUS_STYLES: Record<
  OrderStatus,
  { label: string; className: string; dot: string }
> = {
  PENDING: {
    label: "Pending",
    className: "bg-amber-50 text-amber-700 ring-amber-600/20",
    dot: "bg-amber-500 animate-pulse",
  },
  INVENTORY_RESERVED: {
    label: "Stock reserved",
    className: "bg-sky-50 text-sky-700 ring-sky-600/20",
    dot: "bg-sky-500 animate-pulse",
  },
  CONFIRMED: {
    label: "Confirmed",
    className: "bg-emerald-50 text-emerald-700 ring-emerald-600/20",
    dot: "bg-emerald-500",
  },
  CANCELLED: {
    label: "Cancelled",
    className: "bg-rose-50 text-rose-700 ring-rose-600/20",
    dot: "bg-rose-500",
  },
};

export function StatusBadge({
  status,
  className,
}: {
  status: OrderStatus;
  className?: string;
}) {
  const style = STATUS_STYLES[status] ?? {
    label: status,
    className: "bg-slate-100 text-slate-700 ring-slate-600/10",
    dot: "bg-slate-400",
  };
  return (
    <span
      className={cn(
        "inline-flex items-center gap-1.5 rounded-full px-2.5 py-1 text-xs font-medium ring-1 ring-inset",
        style.className,
        className,
      )}
    >
      <span className={cn("h-1.5 w-1.5 rounded-full", style.dot)} />
      {style.label}
    </span>
  );
}

export function isFinalStatus(status: OrderStatus): boolean {
  return status === "CONFIRMED" || status === "CANCELLED";
}
