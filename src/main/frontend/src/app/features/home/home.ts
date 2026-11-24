import { Component, inject } from '@angular/core';
import { Session } from '../../core/session';
import { SheetPicker } from '../session/sheet-picker';
import { SheetToday } from '../session/sheet-today';
import { SignIn } from '../session/sign-in';

// The one screen: sign in by name, then choose a sheet by id.
@Component({
  selector: 'app-home',
  imports: [SignIn, SheetPicker, SheetToday],
  template: `
    @if (session.user(); as user) {
      <p>Signed in as <strong data-testid="current-user">{{ user }}</strong></p>
      <app-sheet-picker />
      @if (session.sheetId()) {
        <app-sheet-today />
      }
    } @else {
      <app-sign-in />
    }
  `,
})
export class Home {
  protected readonly session = inject(Session);
}
