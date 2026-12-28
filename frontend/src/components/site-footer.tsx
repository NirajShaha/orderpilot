import { Box } from "lucide-react";

export function SiteFooter() {
  return (
    <footer className="mt-auto border-t border-slate-200/70 bg-white/60">
      <div className="mx-auto flex max-w-6xl flex-col items-center justify-between gap-3 px-4 py-7 text-xs text-slate-500 sm:flex-row sm:px-6 lg:px-8">
        <div className="flex items-center gap-2">
          <Box className="h-4 w-4 text-indigo-500" />
          <span className="font-medium text-slate-600">OrderPilot</span>
          <span>· event-driven order platform</span>
        </div>
        <div className="flex flex-wrap items-center justify-center gap-x-4 gap-y-1">
          <span>Spring Boot 4 · Kafka · RabbitMQ · Redis · RustFS · Spring AI</span>
          <a
            href="https://github.com/NirajShaha/orderpilot"
            target="_blank"
            rel="noopener noreferrer"
            className="font-medium text-slate-600 transition-colors hover:text-indigo-600"
          >
            GitHub
          </a>
        </div>
      </div>
    </footer>
  );
}
