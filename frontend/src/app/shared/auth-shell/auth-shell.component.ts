import { Component, input, ChangeDetectionStrategy } from '@angular/core';
import { BrandComponent } from '../brand/brand.component';

@Component({
  selector: 'app-auth-shell',
  imports: [BrandComponent],
  templateUrl: './auth-shell.component.html',
  changeDetection: ChangeDetectionStrategy.Eager,
  styleUrl: './auth-shell.component.scss',
})
export class AuthShellComponent {
  readonly compact = input(false);
}
