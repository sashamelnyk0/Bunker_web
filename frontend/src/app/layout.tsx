import type { Metadata } from "next";
import { Big_Shoulders, Courier_Prime, Public_Sans } from "next/font/google";
import "./globals.css";

const display = Big_Shoulders({
  variable: "--font-big-shoulders",
  subsets: ["latin"],
});

const typed = Courier_Prime({
  variable: "--font-courier-prime",
  weight: ["400", "700"],
  subsets: ["latin"],
});

const sans = Public_Sans({
  variable: "--font-public-sans",
  subsets: ["latin"],
});

export const metadata: Metadata = {
  title: "Bunker",
  description: "A party game of survival and persuasion: argue your way into the last bunker.",
};

export default function RootLayout({ children }: LayoutProps<"/">) {
  return (
    <html lang="en" className={`${display.variable} ${typed.variable} ${sans.variable} h-full antialiased`}>
      <body className="grain min-h-full flex flex-col font-sans">{children}</body>
    </html>
  );
}
