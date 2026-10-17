import { Component, ChangeDetectionStrategy } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-brand',
  imports: [RouterLink],
  template: `
    <a routerLink="/" class="brand" aria-label="MusicMatch, inicio">
      <span class="mark" aria-hidden="true"><i></i><i></i><i></i><i></i></span>
      <strong>Music<span>Match</span></strong>
    </a>
  `,
  changeDetection: ChangeDetectionStrategy.Eager,
  styles: `
    .brand {
      display: inline-flex;
      align-items: center;
      gap: 0.75rem;
      color: inherit;
      text-decoration: none;
    }
    strong {
      font-size: 1.12rem;
      letter-spacing: -0.04em;
    }
    strong span {
      color: var(--brand-accent, var(--soft-red-ink));
    }
    .mark {
      width: 2.4rem;
      height: 2.4rem;
      display: flex;
      align-items: center;
      justify-content: center;
      gap: 3px;
      border: 2px solid currentColor;
      border-radius: 50%;
    }
    i {
      display: block;
      width: 3px;
      background: currentColor;
      border-radius: 4px;
    }
    i:nth-child(1),
    i:nth-child(4) {
      height: 9px;
    }
    i:nth-child(2) {
      height: 18px;
    }
    i:nth-child(3) {
      height: 13px;
    }
  `,
})
export class BrandComponent {}
