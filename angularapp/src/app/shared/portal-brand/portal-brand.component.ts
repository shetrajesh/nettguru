import { Component, Input } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-portal-brand',
  standalone: true,
  imports: [RouterLink],
  templateUrl: './portal-brand.component.html',
  styleUrl: './portal-brand.component.css'
})
export class PortalBrandComponent {
  @Input() homeRoute = '/';
}
