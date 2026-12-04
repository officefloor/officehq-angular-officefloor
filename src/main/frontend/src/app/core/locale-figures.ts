import { DestroyRef, Directive, ElementRef, effect, inject, input } from '@angular/core';
import { Locale } from './locale-api';

/** A figure: the whole text of a cell is a number with two decimals, as the app renders it (1234.56). */
const FIGURE = /^(-?)(\d+)\.(\d{2})$/;
/** Elements whose text is not shown as a cell (or whose text is their value). */
const SKIPPED = new Set(['OPTION', 'TEXTAREA', 'SCRIPT', 'STYLE']);

/** A figure shown in a locale: de groups thousands with a dot and puts a comma before the decimals. */
export function formatFigure(text: string, locale: Locale): string {
  if (locale !== 'de') return text;
  const m = FIGURE.exec(text.trim());
  if (!m) return text;
  const whole = m[2].replace(/\B(?=(\d{3})+(?!\d))/g, '.');
  return text.replace(text.trim(), `${m[1]}${whole},${m[3]}`);
}

/**
 * Shows every figure under the host in the given locale. Templates keep rendering figures as they always
 * have (1234.56); this rewrites each text node that is the whole text of its cell and is such a figure, and
 * keeps it rewritten as the screen changes. Inputs are untouched: entries are typed with a dot as before.
 */
@Directive({ selector: '[appLocaleFigures]' })
export class LocaleFigures {
  readonly locale = input.required<Locale>({ alias: 'appLocaleFigures' });

  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;
  /** What the app rendered into each text node this rewrote, and what this showed instead. */
  private readonly shown = new WeakMap<Text, { source: string; shown: string }>();

  constructor() {
    const observer = new MutationObserver((records) => {
      for (const r of records) {
        if (r.type === 'characterData') this.show(r.target);
        else r.addedNodes.forEach((n) => this.showAll(n));
      }
    });
    observer.observe(this.host, { subtree: true, childList: true, characterData: true });
    inject(DestroyRef).onDestroy(() => observer.disconnect());
    effect(() => {
      this.locale();
      this.showAll(this.host);
    });
  }

  private showAll(root: Node): void {
    if (root.nodeType === Node.TEXT_NODE) {
      this.show(root);
      return;
    }
    const walker = document.createTreeWalker(root, NodeFilter.SHOW_TEXT);
    for (let n = walker.nextNode(); n; n = walker.nextNode()) this.show(n);
  }

  private show(node: Node): void {
    if (!(node instanceof Text)) return;
    const current = node.data;
    const seen = this.shown.get(node);
    // Text this wrote stands for what the app rendered; any other text is the app's own, newly rendered.
    const source = seen && seen.shown === current ? seen.source : current;
    const wanted = this.isCell(node, source) ? formatFigure(source, this.locale()) : source;
    if (wanted !== current) node.data = wanted;
    if (wanted === source) this.shown.delete(node);
    else this.shown.set(node, { source, shown: wanted });
  }

  /** Whether the text is a figure that is the whole text of its element. */
  private isCell(node: Text, source: string): boolean {
    if (!FIGURE.test(source.trim())) return false;
    const parent = node.parentElement;
    if (!parent || SKIPPED.has(parent.tagName)) return false;
    for (const sibling of Array.from(parent.childNodes)) {
      if (sibling === node || sibling.nodeType === Node.COMMENT_NODE) continue;
      if ((sibling.textContent ?? '').trim() !== '') return false;
    }
    return true;
  }
}
