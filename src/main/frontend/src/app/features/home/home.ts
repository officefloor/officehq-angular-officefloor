import { SheetCompare } from '../summary/sheet-compare';
import { Component, inject } from '@angular/core';
import { Session } from '../../core/session';
import { SheetPicker } from '../session/sheet-picker';
import { SheetToday } from '../session/sheet-today';
import { AsOf } from '../session/as-of';
import { PreviewDate } from '../session/preview-date';
import { SignIn } from '../session/sign-in';
import { LocalePicker } from '../session/locale-picker';
import { PeopleList } from '../people/people-list';
import { RatePanel } from '../rates/rate-panel';
import { PeriodPanel } from '../periods/period-panel';
import { SettingsPanel } from '../settings/settings-panel';
import { HolidayPanel } from '../settings/holiday-panel';
import { VoidReasonPanel } from '../settings/void-reason-panel';
import { GradePanel } from '../settings/grade-panel';
import { SummaryPanel } from '../summary/summary-panel';
import { SheetHeader } from '../summary/sheet-header';
import { StewardDashboard } from '../summary/steward-dashboard';
import { ConsolidatedFigures } from '../summary/consolidated-figures';
import { AuditPanel } from '../audit/audit-panel';
import { ActivityPanel } from '../audit/activity-panel';
import { TemplatePanel } from '../claims/template-panel';
import { PoolPanel } from '../pools/pool-panel';
import { CrewPanel } from '../crews/crew-panel';
import { NotePanel } from '../notes/note-panel';
import { TreeSearch } from '../search/tree-search';
import { DuplicateClaims } from '../claims/duplicate-claims';

// The one screen: sign in by name, then choose a sheet by id.
@Component({
  selector: 'app-home',
  imports: [LocalePicker, SheetHeader, StewardDashboard, ConsolidatedFigures, TreeSearch, SignIn, SheetPicker, SheetToday, AsOf, PreviewDate, RatePanel, PeriodPanel, SettingsPanel, HolidayPanel, VoidReasonPanel, GradePanel, TemplatePanel, PoolPanel, CrewPanel, NotePanel, PeopleList, DuplicateClaims, SummaryPanel, SheetCompare, AuditPanel, ActivityPanel],
  template: `
    <app-sheet-header />
    <app-steward-dashboard />
    @if (session.user(); as user) {
      <p>Signed in as <strong data-testid="current-user">{{ user }}</strong></p>
      <app-locale-picker />
      <app-sheet-picker />
      @if (session.sheetId()) {
        <app-sheet-today />
        <app-consolidated-figures />
        <app-tree-search />
        <app-as-of />
        <app-preview-date />
        <app-rate-panel />
        <app-period-panel />
        <app-settings-panel />
        <app-holiday-panel />
        <app-void-reason-panel />
        <app-grade-panel />
        <app-template-panel />
        <app-pool-panel />
        <app-crew-panel />
        <app-note-panel />
        <app-people-list />
        <app-duplicate-claims />
        <app-summary-panel />
        <app-sheet-compare />
        <app-audit-panel />
        <app-activity-panel />
      }
    } @else {
      <app-sign-in />
    }
  `,
})
export class Home {
  protected readonly session = inject(Session);
}
