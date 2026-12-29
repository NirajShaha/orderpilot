"use client";

import {
  useEffect,
  useRef,
  useState,
  type FormEvent,
  type KeyboardEvent,
  type ReactNode,
} from "react";
import { AlertCircle, Bot, Loader2, Send, Sparkles, Trash2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Textarea } from "@/components/ui/textarea";
import { apiPost, errorMessage } from "@/lib/api";
import type { ChatResponse } from "@/lib/types";
import { useRequireAuth } from "@/lib/use-require-auth";
import { cn, initials } from "@/lib/utils";

interface ChatMessage {
  id: string;
  role: "user" | "assistant";
  content: string;
  error?: boolean;
}

const INLINE_TOKEN = /(\*\*[^*\n]+\*\*|__[^_\n]+__|\*[^*\n]+\*|_[^_\n]+_|`[^`\n]+`)/;

function renderInline(text: string): ReactNode[] {
  return text
    .split(INLINE_TOKEN)
    .filter((part) => part.length > 0)
    .map((part, index) => {
      if (part.startsWith("**") && part.endsWith("**") && part.length > 4) {
        return (
          <strong key={index} className="font-semibold text-slate-900">
            {part.slice(2, -2)}
          </strong>
        );
      }
      if (part.startsWith("__") && part.endsWith("__") && part.length > 4) {
        return (
          <strong key={index} className="font-semibold text-slate-900">
            {part.slice(2, -2)}
          </strong>
        );
      }
      if (
        ((part.startsWith("*") && part.endsWith("*")) ||
          (part.startsWith("_") && part.endsWith("_"))) &&
        part.length > 2
      ) {
        return (
          <em key={index} className="italic">
            {part.slice(1, -1)}
          </em>
        );
      }
      if (part.startsWith("`") && part.endsWith("`") && part.length > 2) {
        return (
          <code
            key={index}
            className="rounded bg-slate-100 px-1 py-0.5 font-mono text-[0.85em] text-slate-800"
          >
            {part.slice(1, -1)}
          </code>
        );
      }
      return <span key={index}>{part}</span>;
    });
}

function RichText({ text }: { text: string }) {
  const lines = text.replace(/\r\n/g, "\n").split("\n");
  const blocks: ReactNode[] = [];
  let list: { ordered: boolean; items: string[] } | null = null;
  let listKey = 0;

  const flushList = () => {
    if (!list) {
      return;
    }
    const current = list;
    list = null;
    const Tag = current.ordered ? "ol" : "ul";
    blocks.push(
      <Tag
        key={`list-${listKey++}`}
        className={cn(
          "my-1 space-y-1 pl-5",
          current.ordered ? "list-decimal" : "list-disc",
        )}
      >
        {current.items.map((item, itemIndex) => (
          <li key={itemIndex} className="pl-0.5">
            {renderInline(item)}
          </li>
        ))}
      </Tag>,
    );
  };

  lines.forEach((rawLine, lineIndex) => {
    const line = rawLine.trimEnd();
    const bullet = line.match(/^\s*[-*•]\s+(.*)$/);
    const numbered = line.match(/^\s*\d+[.)]\s+(.*)$/);
    const heading = line.match(/^\s*#{1,6}\s+(.*)$/);

    if (bullet) {
      if (!list || list.ordered) {
        flushList();
        list = { ordered: false, items: [] };
      }
      list.items.push(bullet[1]);
      return;
    }
    if (numbered) {
      if (!list || !list.ordered) {
        flushList();
        list = { ordered: true, items: [] };
      }
      list.items.push(numbered[1]);
      return;
    }

    flushList();
    if (!line.trim()) {
      blocks.push(<div key={`space-${lineIndex}`} className="h-2" aria-hidden="true" />);
      return;
    }
    if (heading) {
      blocks.push(
        <p key={`line-${lineIndex}`} className="font-semibold text-slate-900">
          {renderInline(heading[1])}
        </p>,
      );
      return;
    }
    blocks.push(
      <p key={`line-${lineIndex}`} className="leading-relaxed">
        {renderInline(line)}
      </p>,
    );
  });

  flushList();
  return <div className="space-y-0.5">{blocks}</div>;
}

const SUGGESTIONS = [
  "What products are available in the catalog?",
  "Which products are low on stock?",
  "Show me my recent orders and their status.",
  "How much stock is left for product 1?",
];

export default function AssistantPage() {
  const { user, ready, token } = useRequireAuth();
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [input, setInput] = useState("");
  const [sending, setSending] = useState(false);
  const endRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    endRef.current?.scrollIntoView({ behavior: "smooth", block: "end" });
  }, [messages, sending]);

  async function sendMessage(text?: string) {
    const content = (text ?? input).trim();
    if (!content || sending || !token) {
      return;
    }
    const history = messages
      .filter((message) => !message.error)
      .slice(-10)
      .map((message) => ({ role: message.role, content: message.content }));
    const id = `${Date.now()}-${Math.random().toString(16).slice(2)}`;
    setMessages((current) => [...current, { id, role: "user", content }]);
    setInput("");
    setSending(true);
    try {
      const response = await apiPost<ChatResponse>(
        "/ai/chat",
        { message: content, history },
        { token },
      );
      setMessages((current) => [
        ...current,
        {
          id: `${Date.now()}-${Math.random().toString(16).slice(2)}`,
          role: "assistant",
          content: response.reply,
        },
      ]);
    } catch (err) {
      setMessages((current) => [
        ...current,
        {
          id: `${Date.now()}-${Math.random().toString(16).slice(2)}`,
          role: "assistant",
          content: errorMessage(err),
          error: true,
        },
      ]);
    } finally {
      setSending(false);
    }
  }

  function clearConversation() {
    if (sending) {
      return;
    }
    setMessages([]);
    setInput("");
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    void sendMessage();
  }

  function handleKeyDown(event: KeyboardEvent<HTMLTextAreaElement>) {
    if (event.key === "Enter" && !event.shiftKey) {
      event.preventDefault();
      void sendMessage();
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
    <div className="mx-auto flex w-full max-w-4xl flex-1 flex-col px-4 py-8 sm:px-6 lg:px-8">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h1 className="flex items-center gap-2 text-2xl font-semibold tracking-tight text-slate-900">
            <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-gradient-to-br from-indigo-600 to-violet-600 text-white shadow-sm shadow-indigo-600/25">
              <Sparkles className="h-5 w-5" />
            </span>
            OrderPilot Assistant
          </h1>
          <p className="mt-1 text-sm text-slate-500">
            Ask about products, live stock and your own orders. Powered by Spring AI tool calling.
          </p>
        </div>
        <span className="inline-flex items-center gap-1.5 rounded-full border border-emerald-200 bg-emerald-50 px-3 py-1 text-xs font-medium text-emerald-700">
          <span className="h-1.5 w-1.5 rounded-full bg-emerald-500" /> Spring AI + Gemini
        </span>
      </div>

      <Card className="mt-5 flex h-[68vh] min-h-[440px] max-h-[680px] flex-col overflow-hidden">
        <div className="flex items-center gap-3 border-b border-slate-100 px-4 py-3 sm:px-5">
          <span className="relative flex h-9 w-9 items-center justify-center rounded-full bg-indigo-600 text-white">
            <Bot className="h-5 w-5" />
            <span className="absolute -bottom-0.5 -right-0.5 h-3 w-3 rounded-full border-2 border-white bg-emerald-500" />
          </span>
          <div>
            <p className="text-sm font-semibold text-slate-900">Assistant</p>
            <p className="text-xs text-slate-400">
              Reads catalog, inventory and your orders through service tools
            </p>
          </div>
          <Button
            type="button"
            variant="secondary"
            size="sm"
            onClick={clearConversation}
            disabled={sending || messages.length === 0}
            className="ml-auto"
            title="Clear this conversation"
          >
            <Trash2 className="h-3.5 w-3.5" />
            <span className="hidden sm:inline">New chat</span>
          </Button>
        </div>

        <div
          className="flex-1 space-y-4 overflow-y-auto bg-slate-50/60 px-4 py-5 sm:px-5"
          aria-live="polite"
        >
          {messages.length === 0 ? (
            <div className="flex h-full flex-col items-center justify-center text-center">
              <span className="flex h-14 w-14 items-center justify-center rounded-2xl bg-gradient-to-br from-indigo-100 to-violet-100 text-indigo-600">
                <Bot className="h-7 w-7" />
              </span>
              <h2 className="mt-4 text-base font-semibold text-slate-900">
                Hi {user?.fullName.split(" ")[0] ?? "there"}, what can I check for you?
              </h2>
              <p className="mt-1 max-w-md text-sm text-slate-500">
                I only answer from live data returned by OrderPilot services — I will never make
                up prices, stock counts or order details.
              </p>
              <div className="mt-5 grid w-full max-w-xl gap-2 sm:grid-cols-2">
                {SUGGESTIONS.map((suggestion) => (
                  <button
                    key={suggestion}
                    type="button"
                    onClick={() => void sendMessage(suggestion)}
                    disabled={sending}
                    className="cursor-pointer rounded-xl border border-slate-200 bg-white px-3 py-2.5 text-left text-xs font-medium text-slate-600 shadow-sm transition hover:border-indigo-200 hover:bg-indigo-50/60 hover:text-indigo-700 disabled:cursor-not-allowed disabled:opacity-60"
                  >
                    {suggestion}
                  </button>
                ))}
              </div>
            </div>
          ) : (
            <>
              {messages.map((message) =>
                message.role === "user" ? (
                  <div key={message.id} className="flex justify-end gap-2.5">
                    <div className="max-w-[85%] whitespace-pre-wrap rounded-2xl rounded-br-md bg-indigo-600 px-4 py-2.5 text-sm leading-relaxed text-white shadow-sm">
                      {message.content}
                    </div>
                    <span className="flex h-8 w-8 shrink-0 items-center justify-center rounded-full bg-slate-200 text-[11px] font-semibold text-slate-600">
                      {initials(user?.fullName ?? "You")}
                    </span>
                  </div>
                ) : (
                  <div key={message.id} className="flex items-start gap-2.5">
                    <span className="flex h-8 w-8 shrink-0 items-center justify-center rounded-full bg-indigo-600 text-white">
                      <Bot className="h-4 w-4" />
                    </span>
                    <div
                      className={cn(
                        "max-w-[85%] rounded-2xl rounded-bl-md border px-4 py-2.5 text-sm leading-relaxed shadow-sm",
                        message.error
                          ? "border-rose-200 bg-rose-50 text-rose-700"
                          : "border-slate-200 bg-white text-slate-700",
                      )}
                    >
                      {message.error ? (
                        <span className="flex items-start gap-2">
                          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
                          <span>{message.content}</span>
                        </span>
                      ) : (
                        <RichText text={message.content} />
                      )}
                    </div>
                  </div>
                ),
              )}
              {sending ? (
                <div className="flex items-start gap-2.5">
                  <span className="flex h-8 w-8 shrink-0 items-center justify-center rounded-full bg-indigo-600 text-white">
                    <Bot className="h-4 w-4" />
                  </span>
                  <div className="flex items-center gap-2 rounded-2xl rounded-bl-md border border-slate-200 bg-white px-4 py-3 text-sm text-slate-500 shadow-sm">
                    <span className="flex gap-1">
                      <span className="h-1.5 w-1.5 animate-bounce rounded-full bg-indigo-400 [animation-delay:-0.3s]" />
                      <span className="h-1.5 w-1.5 animate-bounce rounded-full bg-indigo-400 [animation-delay:-0.15s]" />
                      <span className="h-1.5 w-1.5 animate-bounce rounded-full bg-indigo-400" />
                    </span>
                    Checking catalog, stock and orders…
                  </div>
                </div>
              ) : null}
            </>
          )}
          <div ref={endRef} />
        </div>

        <form
          onSubmit={handleSubmit}
          className="border-t border-slate-100 bg-white p-3 sm:p-4"
        >
          <div className="flex items-end gap-2">
            <Textarea
              value={input}
              onChange={(event) => setInput(event.target.value)}
              onKeyDown={handleKeyDown}
              rows={1}
              maxLength={2000}
              placeholder="Ask about products, stock or your orders…"
              aria-label="Message the assistant"
              disabled={sending}
              className="max-h-32 min-h-[44px] resize-none"
            />
            <Button
              type="submit"
              size="lg"
              className="h-11 shrink-0 px-4"
              disabled={sending || !input.trim()}
            >
              {sending ? (
                <Loader2 className="h-4 w-4 animate-spin" />
              ) : (
                <>
                  <Send className="h-4 w-4" />
                  <span className="hidden sm:inline">Send</span>
                </>
              )}
            </Button>
          </div>
          <p className="mt-2 text-xs text-slate-400">
            Enter to send · Shift + Enter for a new line. Follow-up questions remember this
            conversation; answers come from live service data scoped to your account.
          </p>
        </form>
      </Card>
    </div>
  );
}
