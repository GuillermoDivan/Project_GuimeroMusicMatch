import { Component, ChangeDetectionStrategy } from '@angular/core';
import { RouterLink } from '@angular/router';
import { BrandComponent } from '../brand/brand.component';

@Component({
  selector: 'app-not-found',
  imports: [RouterLink, BrandComponent],
  template: `
    <main>
      <app-brand />
      <section>
        <span>404</span>
        <p>PISTA NO ENCONTRADA</p>
        <h1>Este tema no está en la lista.</h1>
        <a routerLink="/">Volver al inicio</a>
      </section>
    </main>
  `,
  changeDetection: ChangeDetectionStrategy.Eager,
  styles: `
    :host {
      display: block;
      min-height: 100dvh;
      color: white;
      background: var(--ink);
    }
    main {
      min-height: 100dvh;
      padding: clamp(1.5rem, 6vw, 5rem);
      display: flex;
      flex-direction: column;
    }
    section {
      margin: auto;
      max-width: 48rem;
      border-left: 0.5rem solid var(--soft-red);
      padding: 1rem 0 1rem clamp(1.5rem, 5vw, 4rem);
    }
    section > span {
      color: var(--bright-blue);
      font-family: Georgia, serif;
      font-size: clamp(6rem, 20vw, 14rem);
      line-height: 0.75;
    }
    p {
      color: #9dbfff;
      font-size: 0.72rem;
      font-weight: 900;
      letter-spacing: 0.2em;
    }
    h1 {
      max-width: 10ch;
      font-family: Georgia, serif;
      font-size: clamp(2.5rem, 7vw, 5rem);
      font-weight: 500;
      line-height: 0.95;
      letter-spacing: -0.05em;
    }
    a {
      color: white;
      font-weight: 800;
      text-underline-offset: 0.35rem;
    }
  `,
})
export class NotFoundComponent {}
