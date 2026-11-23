import { DOCUMENT } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Injectable, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from './session';

/** The locales a user may choose. */
export const LOCALES = ['en', 'de'] as const;
export type AppLocale = (typeof LOCALES)[number];

/** A text that is wholly a figure with two decimals, as the app shows it under en (e.g. -1234.56). */
const FIGURE = /^(\s*)(-?)(\d+)\.(\d{2})(\s*)$/;

/** Elements whose text is not a shown figure (or is a form value), left untouched. */
const SKIP = new Set(['SCRIPT', 'STYLE', 'TEXTAREA', 'OPTION']);

/** A figure under de: a dot every three digits, a comma before the decimals. */
export function deFigure(text: string): string | null {
  const m = FIGURE.exec(text);
  if (!m) return null;
  const whole = m[3].replace(/\B(?=(\d{3})+(?!\d))/g, '.');
  return `${m[1]}${m[2]}${whole},${m[4]}${m[5]}`;
}

/**
 * The signed-in user's locale (en unless chosen, kept per user on the server, never audited) and how
 * the screen shows figures under it. Under de every text on the screen that is wholly a number with
 * two decimals is shown as 1.234,56; under en it is shown as the app renders it. Only the display
 * changes: entries, exports and audit lines keep the dot.
 */
@Injectable({ providedIn: 'root' })
export class UserLocale {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private readonly document = inject(DOCUMENT);

  /** The locale stored for the signed-in user. */
  readonly locale = signal<AppLocale>('en');

  /** Text nodes shown under de: what the app rendered there and what is shown instead. */
  private readonly shown = new Map<Text, { original: string; formatted: string }>();
  private observer: MutationObserver | null = null;

  constructor() {
    effect(() => {
      const user = this.session.user();
      this.locale.set('en');
      if (user) void this.load();
    });
    effect(() => this.apply(this.locale()));
  }

  /** Re-read the signed-in user's locale from the server. */
  async load(): Promise<void> {
    const user = this.session.user();
    try {
      const res = await firstValueFrom(this.http.get<{ locale: string }>('/api/users/locale'));
      if (this.session.user() === user) this.locale.set(asLocale(res.locale));
    } catch {
      /* keep en */
    }
  }

  /** Save the signed-in user's locale; throws when the server refuses it. */
  async save(locale: string): Promise<void> {
    const res = await firstValueFrom(this.http.put<{ locale: string }>('/api/users/locale', { locale }));
    this.locale.set(asLocale(res.locale));
  }

  private apply(locale: AppLocale): void {
    const body = this.document.body;
    const view = this.document.defaultView;
    if (!body || !view || typeof view.MutationObserver === 'undefined') return;
    if (locale === 'de') {
      if (!this.observer) {
        this.observer = new view.MutationObserver((records) => this.onMutations(records));
        this.observer.observe(body, { subtree: true, childList: true, characterData: true });
      }
      this.formatTree(body);
    } else {
      this.observer?.disconnect();
      this.observer = null;
      for (const [node, s] of this.shown) {
        if (node.data === s.formatted) node.data = s.original;
      }
      this.shown.clear();
    }
  }

  private onMutations(records: MutationRecord[]): void {
    for (const r of records) {
      if (r.type === 'characterData') {
        this.formatNode(r.target);
      } else {
        r.addedNodes.forEach((n) => this.formatTree(n));
      }
    }
    for (const node of this.shown.keys()) {
      if (!node.isConnected) this.shown.delete(node);
    }
  }

  private formatTree(root: Node): void {
    if (root.nodeType === Node.TEXT_NODE) {
      this.formatNode(root);
      return;
    }
    const walker = this.document.createTreeWalker(root, NodeFilter.SHOW_TEXT);
    for (let n = walker.nextNode(); n; n = walker.nextNode()) this.formatNode(n);
  }

  private formatNode(node: Node): void {
    if (node.nodeType !== Node.TEXT_NODE) return;
    const text = node as Text;
    const parent = text.parentElement;
    if (!parent || SKIP.has(parent.tagName) || parent.isContentEditable) return;
    const formatted = deFigure(text.data);
    if (formatted === null) return;
    this.shown.set(text, { original: text.data, formatted });
    text.data = formatted;
  }
}

function asLocale(value: string | null | undefined): AppLocale {
  return value === 'de' ? 'de' : 'en';
}
