import { DestroyRef, Directive, ElementRef, effect, inject } from '@angular/core';
import { UserLocale, figureIn } from '../../core/user-locale';

/** Elements whose text is not shown as a figure cell (choices, scripts, typed entries). */
const SKIPPED = new Set(['OPTION', 'SCRIPT', 'STYLE', 'TEXTAREA']);

/**
 * Shows every figure under the host in the signed-in user's locale: any text whose whole (trimmed) text is a
 * number with two decimals is rewritten (see figureIn). The figures the components bind stay as they are (with
 * a dot), so entries, exports and audit lines are unchanged; only what the screen shows is written for the locale.
 */
@Directive({ selector: '[appLocaleFigures]' })
export class LocaleFigures {
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;
  private readonly locale = inject(UserLocale);
  /** Each rewritten text node: the text the component bound, and the text written for the locale. */
  private readonly texts = new WeakMap<Text, { bound: string; shown: string }>();

  constructor() {
    const observer = new MutationObserver((records) => {
      for (const r of records) {
        if (r.type === 'characterData') this.show(r.target as Text);
        else r.addedNodes.forEach((n) => this.walk(n));
      }
    });
    observer.observe(this.host, { subtree: true, childList: true, characterData: true });
    inject(DestroyRef).onDestroy(() => observer.disconnect());
    effect(() => {
      this.locale.current();
      this.walk(this.host);
    });
  }

  private walk(node: Node): void {
    if (node.nodeType === Node.TEXT_NODE) {
      this.show(node as Text);
      return;
    }
    if (node.nodeType !== Node.ELEMENT_NODE || SKIPPED.has((node as Element).tagName)) return;
    node.childNodes.forEach((n) => this.walk(n));
  }

  /** Writes the text node for the locale, keeping what the component bound to it. */
  private show(node: Text): void {
    const parent = node.parentElement;
    if (!parent || SKIPPED.has(parent.tagName)) return;
    const now = node.nodeValue ?? '';
    const seen = this.texts.get(node);
    // the text is the one written here: the component bound nothing new
    const bound = seen && seen.shown === now ? seen.bound : now;
    const trimmed = bound.trim();
    const shown = trimmed ? bound.replace(trimmed, figureIn(this.locale.current(), trimmed)) : bound;
    if (shown === bound && !seen) return;
    this.texts.set(node, { bound, shown });
    if (now !== shown) node.nodeValue = shown;
  }
}
