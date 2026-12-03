import { useId, type ButtonHTMLAttributes, type InputHTMLAttributes, type ReactNode } from "react";

type Variant = "primary" | "secondary" | "danger";

const variants: Record<Variant, string> = {
  primary: "border-2 border-ink bg-manila text-ink hover:bg-[#d3ba7f]",
  secondary: "border-2 border-ink text-ink hover:bg-ink hover:text-paper",
  danger: "border-2 border-stamp text-stamp hover:bg-stamp hover:text-paper",
};

export function Button({
  variant = "primary",
  className = "",
  ...props
}: ButtonHTMLAttributes<HTMLButtonElement> & { variant?: Variant }) {
  return (
    <button
      className={`min-h-11 px-4 py-2 font-display text-lg font-bold uppercase tracking-wide transition-colors disabled:cursor-not-allowed disabled:opacity-45 ${variants[variant]} ${className}`}
      {...props}
    />
  );
}

/** A sheet of paper with a ruled heading. */
export function Sheet({ title, children, className = "" }: { title?: ReactNode; children: ReactNode; className?: string }) {
  return (
    <section className={`on-paper paper-shadow min-w-0 bg-paper p-4 text-ink ${className}`}>
      {title && <h2 className="mb-3 border-b-2 border-ink pb-1 font-display text-2xl font-extrabold uppercase">{title}</h2>}
      {children}
    </section>
  );
}

/** Replaced screen by screen; removed once nothing uses it. */
export const Panel = Sheet;

/** A manila folder: a tab sticking up above a paper body. */
export function Folder({ tab, children, className = "" }: { tab: ReactNode; children: ReactNode; className?: string }) {
  return (
    <div className={`min-w-0 ${className}`}>
      <div className="w-fit max-w-full bg-manila px-6 pt-2 pb-1 text-ink [clip-path:polygon(0_0,calc(100%-14px)_0,100%_100%,0_100%)]">
        <div className="pr-3 font-display text-3xl font-black uppercase tracking-wide break-words">{tab}</div>
      </div>
      <div className="on-paper paper-shadow border-t-8 border-manila bg-paper p-5 text-ink">{children}</div>
    </div>
  );
}

/** A line on a form to write on, with a visible label. */
export function TextInput({ label, className = "", ...props }: InputHTMLAttributes<HTMLInputElement> & { label: string }) {
  const id = useId();
  return (
    <div className="w-full min-w-0">
      <label htmlFor={id} className="block text-sm font-semibold text-faded">
        {label}
      </label>
      <input
        id={id}
        className={`min-h-11 w-full border-b-2 border-ink bg-ink/5 px-2 font-typed text-lg text-ink placeholder:text-faded ${className}`}
        {...props}
      />
    </div>
  );
}

export function Stamp({ tone, children, className = "" }: { tone: "outside" | "inside" | "host"; children: ReactNode; className?: string }) {
  const colour = tone === "outside" ? "border-stamp text-stamp" : "border-approved text-approved";
  return (
    <span className={`inline-block -rotate-6 border-[3px] px-2 font-display text-base font-black uppercase tracking-widest ${colour} ${className}`}>
      {children}
    </span>
  );
}

/** A blacked-out line for something not yet revealed. */
export function Redacted() {
  return (
    <span className="inline-block h-4 w-full max-w-40 bg-ink align-middle">
      <span className="sr-only">not revealed</span>
    </span>
  );
}
