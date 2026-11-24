import { Component, inject } from '@angular/core';
import { Session } from '../../core/session';
import { SheetPicker } from '../session/sheet-picker';
import { SheetToday } from '../session/sheet-today';
import { SignIn } from '../session/sign-in';
import { PeopleList } from '../people/people-list';
import { RatePanel } from '../rates/rate-panel';
import { PeriodPanel } from '../periods/period-panel';
import { SettingsPanel } from '../settings/settings-panel';
import { SummaryPanel } from '../summary/summary-panel';
import { SheetHeader } from '../summary/sheet-header';

// The one screen: sign in by name, then choose a sheet by id.
@Component({
  selector: 'app-home',
  imports: [SheetHeader, SignIn, SheetPicker, SheetToday, RatePanel, PeriodPanel, SettingsPanel, PeopleList, SummaryPanel],
  template: `
    <app-sheet-header />
    @if (session.user(); as user) {
      <p>Signed in as <strong data-testid="current-user">{{ user }}</strong></p>
      <app-sheet-picker />
      @if (session.sheetId()) {
        <app-sheet-today />
        <app-rate-panel />
        <app-period-panel />
        <app-settings-panel />
        <app-people-list />
        <app-summary-panel />
      }
    } @else {
      <app-sign-in />
    }
  `,
})
export class Home {
  protected readonly session = inject(Session);
}
