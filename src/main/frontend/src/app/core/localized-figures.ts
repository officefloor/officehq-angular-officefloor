import { DestroyRef, Directive, ElementRef, afterNextRender, effect, inject } from '@angular/core';
import { Locale, localized } from './locale';

/** Text the screen rendered, and what this directive shows in its place. */
interface Shown {
  rendered: string;
  shown: string;
}

const SKIP = new Set(['SCRIPT', 'STYLE', 'TEXTAREA', 'OPTION']);

/**
 * Shows every figure under its host in the user's locale: any text node whose whole text is a number
 * with two decimals is re-written as the locale shows it, as it is rendered and whenever the locale
 * changes. The components keep rendering figures with a dot; only what is displayed changes.
 */
@Directive({ selector: '[appLocalizedFigures]' })
export class LocalizedFigures {
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly locale = inject(Locale);
  private readonly shown = new WeakMap<Text, Shown>();
  private observer: MutationObserver | null = null;

  constructor() {
    afterNextRender(() => {
      this.observer = new MutationObserver((records) => {
        for (const r of records) {
          if (r.type === 'characterData') this.apply(r.target);
          else r.addedNodes.forEach((n) => this.walk(n));
        }
      });
      this.observer.observe(this.host.nativeElement, { subtree: true, childList: true, characterData: true });
      this.walk(this.host.nativeElement);
    });
    effect(() => {
      this.locale.locale();
      if (this.observer !== null) this.walk(this.host.nativeElement);
    });
    inject(DestroyRef).onDestroy(() => this.observer?.disconnect());
  }

  private walk(node: Node): void {
    if (node.nodeType === Node.TEXT_NODE) {
      this.apply(node);
      return;
    }
    if (node.nodeType !== Node.ELEMENT_NODE) return;
    const walker = document.createTreeWalker(node, NodeFilter.SHOW_TEXT);
    for (let t = walker.nextNode(); t !== null; t = walker.nextNode()) this.apply(t);
  }

  private apply(node: Node): void {
    if (!(node instanceof Text)) return;
    const parent = node.parentElement;
    if (parent === null || SKIP.has(parent.tagName)) return;
    const current = node.data;
    const before = this.shown.get(node);
    const rendered = before !== undefined && before.shown === current ? before.rendered : current;
    const shown = localized(rendered, this.locale.locale());
    this.shown.set(node, { rendered, shown });
    if (shown !== current) node.data = shown;
  }
}
