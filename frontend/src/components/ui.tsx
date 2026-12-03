import type { ButtonHTMLAttributes, ReactNode } from "react";

type Variant = "primary" | "secondary" | "danger";

const variants: Record<Variant, string> = {
  primary: "bg-amber-400 text-stone-950 hover:bg-amber-300",
  secondary: "border border-stone-600 text-stone-200 hover:border-amber-400 hover:text-amber-300",
  danger: "border border-red-800 text-red-300 hover:bg-red-950",
};

export function Button({
  variant = "primary",
  className = "",
  ...props
}: ButtonHTMLAttributes<HTMLButtonElement> & { variant?: Variant }) {
  return (
    <button
      className={`rounded px-4 py-2 text-sm font-semibold transition-colors disabled:cursor-not-allowed disabled:opacity-40 ${variants[variant]} ${className}`}
      {...props}
    />
  );
}

export function Panel({ title, children, className = "" }: { title?: ReactNode; children: ReactNode; className?: string }) {
  return (
    <section className={`rounded-lg border border-stone-800 bg-stone-900/80 p-4 ${className}`}>
      {title && <h2 className="mb-3 font-mono text-xs uppercase tracking-widest text-amber-400">{title}</h2>}
      {children}
    </section>
  );
}

export function TextInput({ className = "", ...props }: React.InputHTMLAttributes<HTMLInputElement>) {
  return (
    <input
      className={`w-full rounded border border-stone-700 bg-stone-950 px-3 py-2 text-stone-100 placeholder:text-stone-600 focus:border-amber-400 focus:outline-none ${className}`}
      {...props}
    />
  );
}
