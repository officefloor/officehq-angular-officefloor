import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

export type Locale = 'en' | 'de';
export const LOCALES: readonly Locale[] = ['en', 'de'];

/** A figure as the store and the screen's logic give it: digits, a dot, two decimals. */
const FIGURE = /^(\s*)(-?)(\d+)\.(\d{2})(\s*)$/;

/** Show a figure ("1234.56") in the locale: under de as "1.234,56"; under en as given. */
export function formatFigure(text: string, locale: Locale): string {
  if (locale !== 'de') return text;
  const m = FIGURE.exec(text);
  if (!m) return text;
  const whole = m[3].replace(/\B(?=(\d{3})+(?!\d))/g, '.');
  return `${m[1]}${m[2]}${whole},${m[4]}${m[5]}`;
}

/**
 * The signed-in user's display locale (en unless chosen, saved per user). Under de every text on the
 * screen whose whole text is a figure with two decimals is shown as 1.234,56. Entries, exports and the
 * store keep the dot form: only the text the screen shows is reformatted, so the components keep
 * producing figures as before.
 */
@Injectable({ providedIn: 'root' })
export class LocaleService {
  private readonly http = inject(HttpClient);
  private loadSeq = 0;

  readonly locale = signal<Locale>('en');

  /** Text nodes this service reformatted: what the app put there, and what is shown instead. */
  private readonly shown = new WeakMap<Text, { original: string; shown: string }>();
  private observer: MutationObserver | null = null;
  private root: Node | null = null;

  /** Re-read the user's locale from the store. */
  async load(user: string): Promise<void> {
    const seq = ++this.loadSeq;
    const res = await firstValueFrom(
      this.http.get<{ locale: string }>(`/api/users/${encodeURIComponent(user)}/locale`),
    );
    if (seq === this.loadSeq) this.apply(asLocale(res.locale));
  }

  /** Save the user's locale; resolves once the store has it and the screen shows it. */
  async save(user: string, locale: Locale): Promise<void> {
    const seq = ++this.loadSeq;
    const res = await firstValueFrom(
      this.http.put<{ locale: string }>(`/api/users/${encodeURIComponent(user)}/locale`, { locale }),
    );
    if (seq === this.loadSeq) this.apply(asLocale(res.locale));
  }

  /** Back to en (signed out). */
  reset(): void {
    ++this.loadSeq;
    this.apply('en');
  }

  /** Keep the figures under this element shown in the locale, as the app changes them. */
  watch(root: Node): void {
    this.observer?.disconnect();
    this.root = root;
    this.observer = new MutationObserver((records) => {
      for (const r of records) {
        if (r.type === 'characterData') this.formatNode(r.target);
        else r.addedNodes.forEach((n) => this.formatTree(n));
      }
    });
    this.observer.observe(root, { subtree: true, childList: true, characterData: true });
    this.formatTree(root);
  }

  unwatch(): void {
    this.observer?.disconnect();
    this.observer = null;
    this.root = null;
  }

  private apply(locale: Locale): void {
    if (this.locale() === locale) return;
    this.locale.set(locale);
    if (this.root) this.formatTree(this.root);
  }

  private formatTree(node: Node): void {
    if (node.nodeType === Node.TEXT_NODE) {
      this.formatNode(node);
      return;
    }
    const doc = node.ownerDocument ?? (node as Document);
    const walker = doc.createTreeWalker(node, NodeFilter.SHOW_TEXT);
    for (let n = walker.nextNode(); n; n = walker.nextNode()) this.formatNode(n);
  }

  private formatNode(node: Node): void {
    if (node.nodeType !== Node.TEXT_NODE) return;
    const text = node as Text;
    const parent = text.parentElement;
    // An option's text can be its value, and a textarea's text is an entry: both keep the dot form.
    if (!parent || parent.closest('option, textarea, script, style')) return;
    const current = text.data;
    const seen = this.shown.get(text);
    // The app wrote a new value since this was last shown: that is the original now.
    const original = seen && seen.shown === current ? seen.original : current;
    const want = formatFigure(original, this.locale());
    if (want === original) {
      if (current !== original) text.data = original;
      this.shown.delete(text);
      return;
    }
    this.shown.set(text, { original, shown: want });
    if (current !== want) text.data = want;
  }
}

function asLocale(value: string | undefined): Locale {
  return value === 'de' ? 'de' : 'en';
}
