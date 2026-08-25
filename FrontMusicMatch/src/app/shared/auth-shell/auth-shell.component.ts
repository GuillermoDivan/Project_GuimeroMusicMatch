import { Component, input } from '@angular/core';
import { BrandComponent } from '../brand/brand.component';

@Component({
  selector: 'app-auth-shell',
  imports: [BrandComponent],
  templateUrl: './auth-shell.component.html',
  styleUrl: './auth-shell.component.scss',
})
export class AuthShellComponent {
  readonly compact = input(false);
}
