import Link from "next/link";
import { Compass } from "lucide-react";
import { buttonVariants } from "@/components/ui/button";

export default function NotFound() {
  return (
    <div className="flex flex-1 items-center justify-center px-4 py-20">
      <div className="flex max-w-md flex-col items-center text-center">
        <span className="flex h-14 w-14 items-center justify-center rounded-2xl bg-indigo-50 text-indigo-600">
          <Compass className="h-7 w-7" />
        </span>
        <p className="mt-5 text-sm font-semibold uppercase tracking-wide text-indigo-600">404</p>
        <h1 className="mt-1 text-2xl font-semibold tracking-tight text-slate-900">
          This page took a wrong turn
        </h1>
        <p className="mt-2 text-sm text-slate-500">
          The page you are looking for does not exist or was moved.
        </p>
        <Link href="/" className={buttonVariants({ className: "mt-6" })}>
          Back to shop
        </Link>
      </div>
    </div>
  );
}
